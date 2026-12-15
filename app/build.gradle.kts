name: Android Release APK

on:
  push:
    branches: [main]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-prod-release:
    runs-on: ubuntu-latest

    steps:
    - name: Checkout Repository
      uses: actions/checkout@v4

    - name: Set up JDK 17
      uses: actions/setup-java@v4
      with:
        java-version: '17'
        distribution: 'temurin'
        cache: gradle

    - name: Setup Secrets & Auto Keystore
      run: |
        echo "LASTFM_API_KEY=${{ secrets.LASTFM_API_KEY }}" > local.properties
        echo "LASTFM_SECRET=${{ secrets.LASTFM_SECRET }}" >> local.properties
        echo "LISTEN_TOGETHER_SERVER=${{ secrets.LISTEN_TOGETHER_SERVER }}" >> local.properties
        echo "ADDON_AUTH_SERVER=${{ secrets.ADDON_AUTH_SERVER }}" >> local.properties

        if [ -n "${{ secrets.KEYSTORE_BASE64 }}" ]; then
          echo "${{ secrets.KEYSTORE_BASE64 }}" | base64 -d > bitchord-release.jks
          STORE_PASS="${{ secrets.KEYSTORE_PASSWORD }}"
          KEY_ALIAS="${{ secrets.KEY_ALIAS }}"
          KEY_PASS="${{ secrets.KEY_PASSWORD }}"
        else
          keytool -genkeypair -v \
            -keystore bitchord-release.jks \
            -alias bitchord \
            -keyalg RSA \
            -keysize 2048 \
            -validity 10000 \
            -storepass bitchord123 \
            -keypass bitchord123 \
            -dname "CN=BitChord, OU=Dev, O=BitChord, L=BKK, S=BKK, C=TH"
          STORE_PASS="bitchord123"
          KEY_ALIAS="bitchord"
          KEY_PASS="bitchord123"
        fi

        {
          echo "storeFile=bitchord-release.jks"
          echo "storePassword=$STORE_PASS"
          echo "keyAlias=$KEY_ALIAS"
          echo "keyPassword=$KEY_PASS"
        } > keystore.properties

    - name: Grant execute permission for gradlew
      run: chmod +x gradlew

    - name: Build Signed Prod Release APK (Phone Only)
      run: ./gradlew :app:assembleProdRelease -Pbitchord.bundleWear=false

    - name: Upload APK to GitHub Releases
      uses: softprops/action-gh-release@v2
      with:
        tag_name: latest-build
        name: BitChord Latest Release
        files: app/build/outputs/apk/prod/release/*.apk
