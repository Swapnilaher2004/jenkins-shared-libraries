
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
        sh """
            set -e

            git config user.name "${gitUserName}"
            git config user.email "${gitUserEmail}"

            # Update main application image
            sed -i "s|image: trainwithshubham/easyshop-app:.*|image: ${appImage}:${imageTag}|g" "${manifestsPath}/08-easyshop-deployment.yaml"

            # Update migration image if the file exists
            if [ -f "${manifestsPath}/12-migration-job.yaml" ]; then
                sed -i "s|image: trainwithshubham/easyshop-migration:.*|image: ${migrationImage}:${imageTag}|g" "${manifestsPath}/12-migration-job.yaml"
            fi

            # Update ingress domain if the file exists
            if [ -f "${manifestsPath}/10-ingress.yaml" ]; then
                sed -i "s|host: .*|host: easyshop.letsdeployit.com|g" "${manifestsPath}/10-ingress.yaml"
            fi

            # Check whether any changes were made
            if git diff --quiet; then
                echo "No changes to commit"
                exit 0
            fi

            git add "${manifestsPath}"/*.yaml

            git commit -m "Update image tags to ${imageTag} and ensure correct domain [ci skip]"

            # Create a temporary authentication script
            cat > .git-askpass.sh <<'EOF'
#!/bin/sh
case "\\$1" in
    *Username*) printf '%s\\\\n' "\\$GIT_USERNAME" ;;
    *Password*) printf '%s\\\\n' "\\$GIT_PASSWORD" ;;
esac
EOF

            chmod 700 .git-askpass.sh

            # Push securely using Jenkins credentials
            set +x
            trap 'rm -f .git-askpass.sh' EXIT

            GIT_ASKPASS="\\$PWD/.git-askpass.sh" GIT_TERMINAL_PROMPT=0 git push origin HEAD:${gitBranch}
        """
    }
}
