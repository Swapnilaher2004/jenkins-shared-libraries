
/**
 * Update Kubernetes manifests with new image tags
 */
def call(Map config = [:]) {

    def imageTag = config.imageTag ?: error("Image tag is required")
    def manifestsPath = config.manifestsPath ?: 'kubernetes'
    def gitCredentials = config.gitCredentials ?: 'github-credentials'
    def gitUserName = config.gitUserName ?: 'Jenkins CI'
    def gitUserEmail = config.gitUserEmail ?: 'jenkins@example.com'
    def gitBranch = config.gitBranch ?: 'master'

    def appImage = config.appImage ?: '01swapnilaher/easyshop-app'
    def migrationImage = config.migrationImage ?: '01swapnilaher/easyshop-migration'

    echo "Updating Kubernetes manifests with image tag: ${imageTag}"

    withCredentials([usernamePassword(
        credentialsId: gitCredentials,
        usernameVariable: 'GIT_USERNAME',
        passwordVariable: 'GIT_PASSWORD'
    )]) {

        withEnv([
            "IMAGE_TAG=${imageTag}",
            "MANIFESTS_PATH=${manifestsPath}",
            "APP_IMAGE=${appImage}",
            "MIGRATION_IMAGE=${migrationImage}",
            "GIT_BRANCH=${gitBranch}",
            "GIT_USER_NAME=${gitUserName}",
            "GIT_USER_EMAIL=${gitUserEmail}"
        ]) {

            sh '''
                set -e

                git config user.name "$GIT_USER_NAME"
                git config user.email "$GIT_USER_EMAIL"

                echo "Updating application image..."

                sed -i "s|image: trainwithshubham/easyshop-app:.*|image: ${APP_IMAGE}:${IMAGE_TAG}|g" "$MANIFESTS_PATH/08-easyshop-deployment.yaml"

                echo "Updating migration image..."

                if [ -f "$MANIFESTS_PATH/12-migration-job.yaml" ]; then
                    sed -i "s|image: trainwithshubham/easyshop-migration:.*|image: ${MIGRATION_IMAGE}:${IMAGE_TAG}|g" "$MANIFESTS_PATH/12-migration-job.yaml"
                fi

                echo "Updating ingress domain..."

                if [ -f "$MANIFESTS_PATH/10-ingress.yaml" ]; then
                    sed -i "s|host: .*|host: easyshop.letsdeployit.com|g" "$MANIFESTS_PATH/10-ingress.yaml"
                fi

                echo "Checking for manifest changes..."

                if git diff --quiet; then
                    echo "No changes to commit"
                    exit 0
                fi

                git add "$MANIFESTS_PATH"/*.yaml

                git commit -m "Update image tags to $IMAGE_TAG [ci skip]"

                cat > .git-askpass.sh <<'EOF'
#!/bin/sh
case "$1" in
    *Username*) printf '%s\n' "$GIT_USERNAME" ;;
    *Password*) printf '%s\n' "$GIT_PASSWORD" ;;
esac
EOF

                chmod 700 .git-askpass.sh

                set +x
                trap 'rm -f .git-askpass.sh' EXIT

                echo "Pushing updated manifests to GitHub..."

                GIT_ASKPASS="$PWD/.git-askpass.sh" GIT_TERMINAL_PROMPT=0 git push origin "HEAD:$GIT_BRANCH"

                echo "Kubernetes manifests updated successfully!"
            '''
        }
    }
}
