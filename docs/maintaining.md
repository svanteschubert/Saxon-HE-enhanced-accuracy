# Maintainer guide

How to build, update and release Svanton. Users find everything they need in the [README](../README.md).

* [Building Saxon from latest Sources](#building-saxon-from-latest-sources)
* [Updating Saxon Version](#updating-saxon-version)
* [Git Branches](#git-branches)
* [GitHub Actions](#github-actions)
* [Publishing to Maven Central](#publishing-to-maven-central)

## Building Saxon from latest Sources

As the Saxon HE sources do not exist on GitHub, I downloaded the sources and the pom.xml from the [Maven Repository](https://mvnrepository.com/artifact/net.sf.saxon/Saxon-HE) into a Maven directory structure.
To make the JAR usable, further artifacts had to be copied from the published SAXON JAR:

* META-INF folder - (but removing all signature information)
* src/main/resources/net/sf/saxon/data/

I have added a [smoke test case](https://github.com/svanteschubert/Saxon-HE/blob/main/src/test/java/net/sf/saxon/DecimalBasedFloatingPointTest.java) to ease debugging from the IDE. The output XML file will be generated as target/generated-sources/out.xml file.
[JDK 25](https://adoptium.net/) (enforced by the pom.xml and pinned for [jenv](https://www.jenv.be/) via the '.java-version' file) and [Maven](https://maven.apache.org/download.cgi) are required as build environment. The original [Saxon of Saxonica](http://saxon.sourceforge.net/) 13 requires at least JDK 17.
Build & smoke test can be executed via command-line by calling: **mvn clean install**

## Updating Saxon Version

The bash script [saxon-update.sh](../saxon-update.sh) downloads a Saxon-HE version from
[Maven Central](https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/) and merges it into `accuracy-feature`. It runs on
Linux and macOS and needs `wget`, `dos2unix` and a JDK.

1. **Keep the current results:** run `mvn -Prelease-check verify` and copy the standalone JAR and `target/release-check/`
   to another place.
1. **Set the new and the current Saxon version** at the top of the script. Commit all changes on `accuracy-feature`;
   otherwise the script does not start.
1. **Run** `./saxon-update.sh`. It commits the new Saxon to `saxon-upstream`, creates the branches of both versions (see
   [Git Branches](#git-branches)) and merges `saxon-upstream` into `accuracy-feature`. If Saxon changed a line that we
   change, too, Git stops with a merge conflict: resolve it and run `git merge --continue`.
1. **Change the version numbers** listed below.
1. **Test again:** `mvn -Prelease-check verify` and `mvn -Pen16931-comparison verify`. Compare the validation reports in
   `target/release-check/svrl/svanton/` with those of the first step. A difference must come from a change of Saxon.
1. **Commit and release**, see [GitHub Actions](#github-actions) and [Publishing to Maven Central](#publishing-to-maven-central).

| File | What to change |
| --- | --- |
| [pom.xml](../pom.xml) | version of Svanton; dependencies as in Saxonica's POM: `git diff Saxon-HE-pom.xml-only~1 Saxon-HE-pom.xml-only`; `stock.saxon.version` and `stock.xmlresolver.version`; in the profile `release-check` the name, address and SHA-256 of Saxonica's ZIP |
| `NumericAccuracyTest` | expected product version |
| `En16931Comparison` | names of the stock JARs, SHA-256 of the stock Saxon-HE JAR |
| `verdict.xsl`, `cases.xml`, `accuracy-examples.xml`, `AccuracyExamplesTest` | Saxon version in texts |
| `NOTICE.txt`, `deployment.yml`, `README.md`, `docs/` | version numbers |

**Merge instead of rebase:** until Saxon 13.0, the script rebased our commits on the new Saxon. That rewrites published
and signed commits, needs a forced push, and removes the release tags from the branch. For Saxon 13.1 we tried both ways:
they give exactly the same files.

**Known problem:** the script does not remove old files from `src/main/resources`. So `normalizationData.xml`, `sef/` and
`w3c/` in `net/sf/saxon/data`, left over from Saxon 10.3 and 12.4, are still part of the Svanton JAR.

### Update from Saxon 13.0 to 13.1

[Saxon 13.1](https://blog.saxonica.com/announcements/2026/10/saxon-13.1.html) of 15 October 2026 is a maintenance release
with more than sixty fixes in SaxonJ and SaxonCS. We updated on 22 December 2026, before the release of 13.1.1-BETA:

* 75 Java files of Saxon changed. Only one of them, `AbstractNumberer`, is among the 45 files that Svanton changes. There was
  no conflict.
* All results stayed the same: 251,000 generated calculations and stylesheets and the validation reports of 16 invoices are
  identical on both versions. All tests, the EN16931 comparison and the release check pass.
* Saxon 13.1 does not correct any calculation of the README tables. The fork is still needed.
* SaxonC 13.1.1 fixes a security problem of SaxonC only; there is no SaxonJ 13.1.1.

## Git Branches

1. **accuracy-feature** (our feature branch - our feature on top of the Saxon functionality) - ***we only commit to this branch!***</br>
   Our feature branch that will be continuously updated.
   Contains the script and everything on top of existing Saxon.
   The SAXON sources (saxon-upstream) are merged into it.
1. **saxon-upstream** (automatic generated - don't touch)</br>
   As Saxon is not available on GitHub we need to create the sources from the Maven source & binary JAR (downloaded, extracted and normalized (dos2unix) via our bash script)
   Only the Java sources of Saxon (without the pom.xml resulting into continuous merge conflicts (e.g. version number changes)).
   The required parts of the Maven Saxon sources and binaries JAR are being added on top of this branch.
1. **SAXON-HE-v&lt;VERSION&gt;** (original Saxon sources - ***could be used for other features on top of Saxon***)</br>
   Branch with original Saxon functionality.
   Forks the saxon-upstream of Saxon source & binary JARs with adding first the original Saxon pom.xml also downloaded from Maven.
   With an additional commit overwriting this pom.xml with our feature branch pom.xml to allow the Saxon sources to be able to build.
1. **SAXON-HE-accuracy-v&lt;VERSION&gt;** (our feature-enriched Saxon sources - ***could be used for maintenance***)</br>
This branch provides the maintenance branch of our enriched Saxon sources.
The script creates it from our feature branch (accuracy-feature) before it merges the next Saxon version.
1. **prototyping** (deprecated (pure historical) - don't touch)</br>
   Initial work before it was later refactored to be automated by bash script 'saxon-update.sh'.
1. **basics** (deprecated (pure historical) - don't touch)</br>
   Branch the initial bash script was started.

## GitHub Actions

There are two GitHub Actions

1. [Build](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/blob/accuracy-feature/.github/workflows/maven.yml): Triggered by every push or pull-request on the default branch.
2. [Deployment](https://github.com/svanteschubert/Saxon-HE-enhanced-accuracy/blob/accuracy-feature/.github/workflows/deployment.yml): Triggered by pushing a tag `v<version>`, where `<version>` must be the version of the pom.xml.
   It runs `mvn -Prelease-check verify` and creates a **draft** GitHub release with the ZIP, the standalone JAR and
   the release check report. A version with `-alpha`, `-beta`, `-BETA`, `-rc` or `-SNAPSHOT` is marked as a pre-release.
   Review the draft on GitHub and publish it yourself. Maven Central is not touched. For instance:
   1. **git tag -sm <TAG_MESSAGE> <TAG_LABEL>**</br>
       e.g. "*git tag -sm v13.1.1-BETA v13.1.1-BETA*" # using -s to sign the tag & -m is taking the next parameter as message
   2. **git push origin accuracy-feature saxon-upstream <TAG_LABEL>** # after an update also push the branches of the new Saxon version

## Publishing to Maven Central

Use the project's Maven Wrapper (`./mvnw`, or `mvnw.cmd` on Windows), pinned to
**Maven 3.9.16**, for the `central-release` profile. Check with `./mvnw --version`.
The wrapper downloads the pinned distribution on first use and checks its SHA-256 checksum.
If using an installed `mvn` instead, it must be Maven **3.9.x** (3.9.2 or newer).
Maven 3.10 writes `maven-metadata-local.xml`
into the staging directory, and `central-publishing-maven-plugin` 0.11.0 leaves it in the
uploaded bundle. Central then rejects the artifact's parent directory with
`Bundle has content that does NOT have a .pom file`, even though the version directory
contains the correct POM. The release profile checks the Maven version before building;
ordinary builds can still use Maven 3.10. After switching from Maven 3.10, use a clean
build to remove its staging metadata.

Maven Central accepts a release such as `13.1.1-BETA` only if every file is signed with GPG.
The profile `central-release` uses `maven-gpg-plugin` in the `verify` phase to sign the POM,
main JAR, standalone JAR, sources JAR and Javadoc JAR. To build, test and sign locally:

~~~ bash
./mvnw -Prelease-check,central-release verify -Dgpg.keyname=YOUR_KEY_FINGERPRINT
~~~

Use the fingerprint of your existing signing key.
You can omit `-Dgpg.keyname` if your default GPG key is correct, or if `gpg.keyname` is already
set in an active profile in `~/.m2/settings.xml`. Detached signatures are written to `target/gpg/`.
The `verify` command does not upload anything. To upload the signed release:

~~~ bash
./mvnw -Prelease-check,central-release clean deploy -Dgpg.keyname=YOUR_KEY_FINGERPRINT
~~~

This builds and tests the release, runs the release check, signs the files and uploads them to the
[Central Portal](https://central.sonatype.com/publishing/deployments). There the release waits for a manual
click on *Publish*. A published version can neither be replaced nor deleted.

* Run the command without `-B`, so that GPG can ask for the passphrase of the key.
  Let `gpg-agent` handle the passphrase.
* The public key must be on a key server that Central reads, such as
  [keys.openpgp.org](https://keys.openpgp.org) or [keyserver.ubuntu.com](https://keyserver.ubuntu.com).
* The upload needs a Central Portal token as server `central` in `~/.m2/settings.xml`.
* A `-SNAPSHOT` version is uploaded by `mvn deploy` alone and needs no signature.
