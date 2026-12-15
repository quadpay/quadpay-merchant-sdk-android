# QuadPay Android SDK

This is standard Quadpay toolkit for Android, used for full integrations and consumed by the React Native Bridge.

# Requirements to use and publish
- [Gradle](https://gradle.org/releases/): Note - Mac / Unix / Linux users can download this with apt-get
- [Android Studio](https://developer.android.com/studio/?gclid=Cj0KCQjwsLWDBhCmARIsAPSL3_0h0gvZcAQ8FS3T1-btXWWbwre8NlIogVC2Xi3_Sww1bPKmtIHlFI8aAubIEALw_wcB&gclsrc=aw.ds): For development and publishing
- [Access to Sonatype Central Portal](https://central.sonatype.com): For publishing and releasing artifacts. You need an account with access to the com.quadpay namespace (check under View Namespaces).

# How To Use
Simply navigate to the 'Run' tab of Android Studio and run the example - This will begin an Android simulation of the Quadpay checkout.

# How To Publish
1. In central.sonatype.com, go to your account menu → **Generate User Token**. Put the token's username and password in **mavenUsername** and **mavenPassword** in gradle.properties (do not use your login password, and do not commit these).
2. Run `gradle wrapper` in the Android Studio terminal in the top-level repository. This will generate the gradle wrapper.
3. Run `gradlew build` in the Android Studio terminal in the top-level repository. This will build necessary artifacts and the aar (Android Studio SDK).
4. Run `gradlew createJar` in the Android Studio terminal in the top-level repository. This will generate the quadpay versioned jar that contains all of the class files.
5. In publish.gradle, replace signingKey in the 'signing' section with the entire file contents of keyfile.txt in Quadpay Android SDK Secret Key in 1Password. This is a long block of text and should have a newline at the end.
6. In publish.gradle, replace signingPassword in the 'signing' section with Quadpay Android SDK Secret Key passphrase's value from 1Password.
7. Run `gradlew publish`. This uploads the artifacts to the Central Portal staging API.
8. Hand the staging repository over to the Portal (replace `<token>` with base64 of `username:password` from your user token):
   `curl -X POST -H "Authorization: Bearer <token>" "https://ossrh-staging-api.central.sonatype.com/service/local/staging/deploy/maven2/manual/upload/defaultRepository/com.quadpay?publishing_type=user_managed"`
   (If `gradlew publish` was run from a different IP than this curl, use the search/upload-by-key endpoints from the Sonatype docs instead.)
9. Visit https://central.sonatype.com/publishing/deployments and login. Your deployment should appear and move from 'Validating' to 'Validated'.
10. Click 'Publish' on the validated deployment (or 'Drop' to discard it).
11. After about 10 minutes, you should see your newly versioned project in its own folder [here](https://repo1.maven.org/maven2/com/quadpay/quadpay).