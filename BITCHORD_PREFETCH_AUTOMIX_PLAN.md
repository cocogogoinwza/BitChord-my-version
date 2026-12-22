# BitChord + my-tidal-addon: แผนอัปเกรด Prefetch ให้ Automix และเพลย์ลิสต์ YouTube ลื่นสุดขีด

> เอกสารสรุปสิ่งที่ทำไปแล้ว ปัญหาที่เพิ่งเจอจาก Log จริงบน Render และแผนการแก้ต่อให้ระบบ **`POST /prefetch`** ทำงานได้กับทุกคิว (ทั้งเพลงจาก Addon โดยตรง และเพลย์ลิสต์ YouTube ที่ใช้ Tidal Addon แทนที่ตอนเล่น)

---

## 1. สถานะปัจจุบัน (สิ่งที่ทำเสร็จแล้ว)

### ฝั่งเซิร์ฟเวอร์: `my-tidal-addon` (Render)
* **`STREAM_TTL` = 20 นาที (1,200 วิ):** เก็บลิงก์เพลงและ Atmos twin ไว้ใน `STREAM_CACHE` นานขึ้น
* **Token Refresh Buffer = 5 นาที (300 วิ):** ต่ออายุ `access_token` ล่วงหน้าก่อนหมดอายุ
* **เพิ่ม `POST /prefetch` และ `POST /{mode}/prefetch`:** รับ `track_ids` ได้สูงสุด 3 เพลงต่อรอบ แล้วให้ `BackgroundTasks` ของ FastAPI ไปอุ่น `STREAM_CACHE` แบบไม่บล็อก
* **Fallback อัตโนมัติทำงานดีแล้ว:** ถ้าเพลงไหน `EAC3_JOC` โดน `403 CLIENT_NOT_ENTITLED` ระบบจะสลับไปดึง `FLAC_HIRES` / `FLAC` / `AACLC` มาให้เอง

### ฝั่งแอป: `BitChord-my-version` (Android)
* **`PlaybackService.kt`:** ขยาย `FAR_BUFFER_BYTES` จาก **8 MB → 64 MB**
* **`AddonClient.kt`:** เพิ่ม `suspend fun prefetch(trackIds, tier = "LOSSLESS", stereoOnly = false)` ยิง `POST /prefetch` ใน `Dispatchers.IO`
* **`AddonSource.kt`:** เปิด `suspend fun prefetch(trackIds)` ให้เรียกใช้จากภายนอกได้
* **`AudioCache.kt`:** เพิ่มโค้ดดักกลุ่มเพลงจาก Addon (`addonGroups`) ใน `prefetchQueue()` เพื่อสั่ง `addon.prefetch(ids.take(3))`

---

## 2. ปัญหาที่เพิ่งเจอจาก Log จริง

จากการเปิดเพลย์ลิสต์ `FEELIN' DOWN` แล้วเช็ก Log บน Render พบว่า **`POST /prefetch` ไม่ถูกยิงเลย** เพราะ 2 สาเหตุหลัก:

1. **เพลงในเพลย์ลิสต์ยังเป็น YouTube ID ตอนอยู่ในคิว:**
   * ใน `AudioCache.kt` เราเขียนกรองด้วย `SourceRegistry.parseTrackKey(it)`
   * เพลงจากเพลย์ลิสต์ (เช่น *Last Kiss (Taylor's Version)*, *Dear Reader*, *cowboy like me*) ยังไม่ใช่ Key ของ Addon ตอนอยู่ในคิว ทำให้ `addonGroups` ว่างเปล่า -> ไม่มีการยิง `POST /prefetch`
   * แอปเพิ่งมาเรียก `GET /taylor_swift131989/search?quality=DOLBY_ATMOS&atmos=auto&title=...` ตอนที่กำลังจะกดเล่นเพลงนั้นเท่านั้น

2. **ค่า `tier` ใน `prefetch()` ไม่ตรงกับตอนเล่นจริง:**
   * ใน `AddonClient.kt` ตอนนี้ตั้งค่าเริ่มต้น `tier = "LOSSLESS"`
   * แต่ใน Log จริง แอปยิง `quality=DOLBY_ATMOS&atmos=auto`
   * ถ้า Render ใช้ `quality` มาแยก `cache_key` ใน `STREAM_CACHE` การ prefetch ด้วย `"LOSSLESS"` จะไปอุ่นคนละช่องกับตอนเล่นจริง

---

## 3. สิ่งที่ต้องทำและจุดที่ต้องแก้ต่อ

### งานที่ 1: ปรับ `AddonClient.kt` และ `AddonSource.kt` ให้ส่ง `tier` ตรงกับโหมดที่เล่นจริง
* **ไฟล์:**
  * `app/src/main/java/com/music/bitchord/data/sources/addon/AddonClient.kt`
  * `app/src/main/java/com/music/bitchord/data/sources/AddonSource.kt`
* **สิ่งที่ต้องแก้:**
  * เปลี่ยนค่าเริ่มต้นของ `tier` ใน `prefetch()` หรือส่งค่าคุณภาพปัจจุบันของแอป (`DOLBY_ATMOS` / `LOSSLESS` / `stereoOnly`) เข้าไปให้ตรงกับตอนเรียก `stream()`
* **ช่วยแก้อะไร:**
  * ทำให้ `cache_key` บน Render ตรงกัน 100% ระหว่างตอน `POST /prefetch` กับตอน `GET /stream` ไม่เสียเที่ยวยิงไปอุ่นผิดช่อง

### งานที่ 2: แก้ `AudioCache.kt` ให้รองรับการพรีเฟ็ตช์คิว YouTube ที่ใช้ Tidal Addon แทนที่
* **ไฟล์:**
  * `app/src/main/java/com/music/bitchord/playback/AudioCache.kt`
* **สิ่งที่ต้องแก้:**
  * เช็กจุดที่แอปเอาเพลงจากคิวไปทำ `search` / `resolve` หา Track ID ของ Addon ล่วงหน้า (หรือเชื่อมกับ `StreamResolver`)
  * เมื่อได้ `trackId` ของ Tidal สำหรับเพลงถัดไป (1–3 เพลงข้างหน้า) ให้สั่ง `addon.prefetch(...)` ยิงเข้า `POST /prefetch` บน Render ทันที
* **ช่วยแก้อะไร:**
  * ทำให้เพลย์ลิสต์ YouTube อย่าง `FEELIN' DOWN` ได้รับอานิสงส์จาก `POST /prefetch` ด้วย ไม่ใช่แค่เพลงที่กดเสิร์ชตรงจากหน้า Addon

### งานที่ 3: เช็ก Log ยืนยันบน Render หลังอัปเดต
* เปิดเพลย์ลิสต์ `FEELIN' DOWN` แล้วพิมพ์คำว่า `prefetch` ในช่อง **Search logs** ของ Render
* **ผลลัพธ์ที่ต้องเห็น:**
  * มีบรรทัด `POST /taylor_swift131989/prefetch?quality=DOLBY_ATMOS&atmos=auto HTTP/1.1" 200 OK`
  * พอถึงจังหวะเปลี่ยนเพลงหรือ Automix ในเพลงถัดไป แอปจะดึงลิงก์จาก `STREAM_CACHE` ได้ทันที

---

## 4. สิ่งที่เราจะได้หลังจากแก้ครบชุดนี้

| ส่วน | ก่อนแก้รอบนี้ | หลังแก้ครบชุดนี้ |
| :--- | :--- | :--- |
| **คิวจาก Addon โดยตรง** | ยิง `POST /prefetch` ได้ แต่ `tier` เป็น `LOSSLESS` | ยิง `POST /prefetch` ตรงคีย์ `DOLBY_ATMOS` เป๊ะ |
| **คิวจากเพลย์ลิสต์ YouTube** | ไม่ยิง `/prefetch` เลย รอ `search` ตอนเปลี่ยนเพลง | แอบจองลิงก์ + Atmos twin ล่วงหน้าตั้งแต่ต้นเพลง |
| **ความลื่นของ Automix** | รอ API + Atmos twin ทุกครั้งที่เปลี่ยนเพลง | หยิบลิงก์จาก RAM Render ได้ทันที แล้วดูดเสียงเข้า Buffer `64 MB` |

---

## 5. ข้อจำกัดที่ควรรู้ไว้
* `POST /prefetch` อุ่นเฉพาะ **ลิงก์เพลง (URL/Manifest)** บน Render เท่านั้น **ไม่ได้แอบดาวน์โหลดไฟล์เสียงจริง (Bytes)** ลงเครื่องล่วงหน้า
* ความเร็วตอนดูดไฟล์เสียงท่อนแรกของเพลงใหม่เข้า RAM มือถือยังขึ้นอยู่กับความแรงของเน็ต 4G/Wi-Fi ณ ตอนนั้น แต่ตัดคอขวดที่ช้าที่สุด (จังหวะรอถาม API + เช็ก Atmos twin) ออกไปหมดแล้ว
