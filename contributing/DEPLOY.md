# Publishing a new version

Releases are built, signed and uploaded to Maven Central by the
[release workflow](.github/workflows/release.yml) when a `v*` tag is pushed.

1. On an up-to-date `main` with a clean working tree, prepare the release.
   This sets the version and `outputTimestamp`, runs the tests, commits, tags
   `v<version>` and bumps to the next snapshot (locally only):

   ```sh
   mvn release:prepare -DreleaseVersion=0.1.0 -DdevelopmentVersion=0.2.0-SNAPSHOT
   ```

2. Push the commits and the tag:

   ```sh
   git push origin main
   git push origin v0.1.0
   mvn release:clean
   ```

3. In the **Actions** tab, approve the deployment to the `release` environment.

4. When the workflow is done, review the deployment on
   https://central.sonatype.com/publishing/deployments and click **Publish**
   (or **Drop** it, fix the problem, delete the tag and start over).
   It shows up on Maven Central after roughly 15–30 minutes.
