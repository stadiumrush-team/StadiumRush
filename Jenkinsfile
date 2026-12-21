// Pipeline CI de StadiumRush avec notifications Slack.
// Prérequis Jenkins : Java 21, Maven, plugin « Slack Notification »
// et un credential « Secret text » nommé slack-token (voir jenkins/README.md).

// Envoie un message Slack. Une panne de Slack ne fait pas échouer le build.
void notifierSlack(String couleur, String titre) {
    slackSend(
        color: couleur,
        message: "${titre}\n" +
                 "Job : ${env.JOB_NAME} #${env.BUILD_NUMBER}\n" +
                 "Branche : ${env.GIT_BRANCH ?: 'inconnue'}\n" +
                 "Durée : ${currentBuild.durationString.replace(' and counting', '')}\n" +
                 "<${env.BUILD_URL}|Ouvrir le build>"
    )
}

pipeline {
    agent any

    parameters {
        booleanParam(name: 'SIMULER_ECHEC', defaultValue: false,
                description: 'Fait échouer le build volontairement, pour vérifier la notification Slack d\'échec')
    }

    options {
        timestamps()
        disableConcurrentBuilds()
        skipDefaultCheckout()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    // checkout renvoie les infos Git : on garde la branche pour le message Slack
                    env.GIT_BRANCH = checkout(scm).GIT_BRANCH
                }
                notifierSlack('#439FE0', 'Build démarré')
            }
        }

        stage('Compilation') {
            steps {
                sh 'mvn -B -ntp -T 1C clean compile'
            }
        }

        stage('Tests') {
            steps {
                sh 'mvn -B -ntp -T 1C test'
            }
            post {
                always {
                    junit testResults: '**/target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }

        stage('Échec simulé') {
            when { expression { params.SIMULER_ECHEC } }
            steps {
                error 'Échec volontaire (SIMULER_ECHEC)'
            }
        }

        stage('Package') {
            steps {
                sh 'mvn -B -ntp -T 1C package -DskipTests'
                archiveArtifacts artifacts: '**/target/*.jar', fingerprint: true
            }
        }
    }

    post {
        success  { notifierSlack('good', 'Build réussi') }
        unstable { notifierSlack('warning', 'Build instable : des tests ont échoué') }
        failure  { notifierSlack('danger', 'Build en échec') }
        aborted  { notifierSlack('#808080', 'Build annulé') }
    }
}
