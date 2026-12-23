#!/bin/bash
# -e causes the shell to exit if any subcommand or pipeline returns a non-zero status
# -v causes the shell to view each command
set -e -v

# !!! PLEASE UPDATE BOTH VARIABLES!!!
# !! -> 1. Version number of the Saxon release to be downloaded/merged with!
SAXON_NEXT_VERSION="13.1"
# !! -> 2. Version number of the Saxon release currently used, to keep it as branch before the merge!
SAXON_CURRENT_VERSION="13.0"


# Do not change below the line...
# --------------------------------------------------------
UPSTREAM_BRANCH=saxon-upstream
FEATURE_BRANCH=accuracy-feature

echo Going to update SAXON $SAXON_CURRENT_VERSION to new version $SAXON_NEXT_VERSION

# Check if the tag already exists, it should not exist, if -> exit!
if git show-ref --verify --quiet refs/heads/Saxon-HE-v${SAXON_NEXT_VERSION}; then
    echo ERROR:
    echo Saxon version $SAXON_CURRENT_VERSION was already previously updated as git branch "Saxon-HE-v${SAXON_NEXT_VERSION}" exists!
    echo Please update the SAXON_NEXT_VERSION variable in the ./saxon-update.sh bash script!
    exit 1
fi
# The script changes branches, therefore every change has to be committed before
if [ -n "$(git status --porcelain)" ]; then
    echo ERROR: There are uncommitted changes. Please commit or stash them first!
    exit 1
fi



### UPDATE-SAXON-1: GET SOURCES FROM "MAVEN SOURCES JAR"

# Updating the GIT branch '${UPSTREAM_BRANCH}' with the latest Saxon release
git checkout ${UPSTREAM_BRANCH}

# remove all files so updates that drop files will be recognized (only files known to Git)
git rm -r -q src/main/java
mkdir -p ./src/main/java
cd ./src/main/java
# get latest sources from https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/
wget https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/${SAXON_NEXT_VERSION}/Saxon-HE-${SAXON_NEXT_VERSION}-sources.jar
# extract zip/jar - avoiding any log output by '> /dev/null'
jar -xf Saxon-HE-${SAXON_NEXT_VERSION}-sources.jar > /dev/null
rm      Saxon-HE-${SAXON_NEXT_VERSION}-sources.jar
rm -rf ./META-INF ## contains mostly signed hashes (no need as we are breaking the signs by patching Saxon therefore removed), manifest.mf will be replaced
# Source Code Normalization: Trying to avoid the common Windows/Linux whitespace problems
find . -type f | xargs dos2unix -q
cd ../../..
# Never add everything: on this branch, Git does not ignore untracked files such as the .DS_Store of macOS
git add -A src/main/java ':!*.DS_Store'
# Only if there is something to commit. If the commit fails, e.g. its signature, the script stops
git diff --cached --quiet || git commit -m"Saxon ${SAXON_NEXT_VERSION}: Overtaking from the Maven Source JAR all sources."



### UPDATE-SAXON-2: GET SAXON RESOURCES FROM "MAVEN BINARY JAR"

mkdir -p ./src/main/resources
cd ./src/main/resources
wget https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/${SAXON_NEXT_VERSION}/Saxon-HE-${SAXON_NEXT_VERSION}.jar
jar -xf Saxon-HE-${SAXON_NEXT_VERSION}.jar > /dev/null
rm      Saxon-HE-${SAXON_NEXT_VERSION}.jar
# recursivly remove all class files
find . -iname *.class | xargs rm -rf
# find with multiple suffixes (case insenstive):
#      -type f - only search for files (not directories)
#      \( & \) - are needed for the -type f to apply to all arguments
#      -o - logical OR operator
#      -iname - like -name, but the match is case insensitive
# Normalizing line endings to from DOS to Linux to reduce noise
find . -type f \( -iname \*.dtd -o -iname \*.ent -o -iname \*.mod -o -iname \*.scm -o -iname \*.xml -o -iname \*.xsd -o -iname \*.xsl \) | xargs dos2unix -q
# Removing Saxon's MANIFEST file including the signature (hashes) of signed JAVA files, as we are going to alter some anyway to improve accuracy
find . -type f \( -iname \*.mf -o -iname \*.sf -o -iname \*.rsa \) | xargs rm -rf
git add -A . ':!*.DS_Store'
cd ../java
rm -rf META-INF
cd ../../..
git add -A src/main ':!*.DS_Store'
# Only if there is something to commit. If the commit fails, e.g. its signature, the script stops
git diff --cached --quiet || git commit -m"Saxon ${SAXON_NEXT_VERSION}: Overtaking from the Maven binary JAR all none-class files."
# SAXON files represented by this branch should be functionally equal to official Saxon deliverable (without signing) but pom.xml is missing


### UPDATE-SAXON-3: GET SAXON POM FROM "MAVEN POM" (own branch)
## Not able to build via Saxon Maven pom.xml - Saxon is build originally by ANT
# Creating new branch for Saxon with the pom.xml to avoid merge conflicts
git checkout Saxon-HE-pom.xml-only
wget https://repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/${SAXON_NEXT_VERSION}/Saxon-HE-${SAXON_NEXT_VERSION}.pom
# -f gives no error if no pom.xml exists
rm -f pom.xml
mv Saxon-HE-${SAXON_NEXT_VERSION}.pom pom.xml
dos2unix -q pom.xml
git add pom.xml
# Only if there is something to commit. If the commit fails, e.g. its signature, the script stops
git diff --cached --quiet || git commit -m"Saxon ${SAXON_NEXT_VERSION} original pom.xml: Overtaking from Maven repository the pom.xml."

### UPDATE-SAXON-4: FORK SAXON UPSTREAM as RELEASE branch and update pom.xml (original and building one from feature branch on top)
git checkout ${UPSTREAM_BRANCH}
git checkout -b Saxon-HE-v${SAXON_NEXT_VERSION}
git show Saxon-HE-pom.xml-only:pom.xml > pom.xml
git add pom.xml
git diff --cached --quiet || git commit -m"Saxon ${SAXON_NEXT_VERSION} original pom.xml: Overtaking from Maven repository the pom.xml."
# Git-branch-copy: Overwriting the incomplete saxon pom.xml with our new pom.xml from the feature branch (to avoid merge conflicts)
git show ${FEATURE_BRANCH}:pom.xml > pom.xml
# Adjusting build version according to above SAXON_NEXT_VERSION
# sed flag -i for in-place editing, substitute line 6 - NOTE: using ' for literal and " for variable
# (-i with a suffix works with the sed of Linux and of macOS)
sed -i.bak 's/<version>'"${SAXON_CURRENT_VERSION}"'<\/version>/<version>'"${SAXON_NEXT_VERSION}"'<\/version>/g' pom.xml
rm pom.xml.bak
git add pom.xml
# Only if there is something to commit. If the commit fails, e.g. its signature, the script stops
git diff --cached --quiet || git commit -m"Saxon ${SAXON_NEXT_VERSION} with our buildable pom.xml."


### MERGE-FEATURE-BRANCH: Merge the latest Saxon release!
## A merge keeps our published and signed commits, and the release tags stay part of the branch. A rebase would rewrite all of them.
git checkout ${FEATURE_BRANCH}
## Keep the state based on the previous Saxon version as a branch for maintenance
git branch Saxon-HE-accuracy-v${SAXON_CURRENT_VERSION}
git merge --no-edit -m"Merge Saxon ${SAXON_NEXT_VERSION} into ${FEATURE_BRANCH}" ${UPSTREAM_BRANCH}

echo Saxon ${SAXON_NEXT_VERSION} is merged. Now adapt the version numbers, see "Updating Saxon Version" in docs/maintaining.md, and run all tests!
