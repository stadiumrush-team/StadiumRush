// Pipeline CI de StadiumRush avec analyse de sécurité (SAST) SonarQube.
// Prérequis Jenkins : Java 21, Maven, plugin « SonarQube Scanner »
// et un serveur nommé SonarQube (voir ci/README.md).
pipeline {
    agent any

    environment {
        // Docker a peu de mémoire : on limite Maven et l'analyse
        MAVEN_OPTS = '-Xmx256m'
        SONAR_SCANNER_JAVA_OPTS = '-Xmx320m'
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
                checkout scm
            }
        }

        stage('Compilation') {
            steps {
                sh 'mvn -B -ntp clean test-compile'
            }
        }

        stage('Tests') {
            steps {
                sh 'mvn -B -ntp test'
            }
            post {
                always {
                    junit testResults: '**/target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }

        stage('Analyse SonarQube') {
            steps {
                withSonarQubeEnv('SonarQube') {
                    sh '''mvn -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar \
                        -Dsonar.projectKey=stadiumrush -Dsonar.projectName=StadiumRush'''
                }
            }
        }

        stage('Quality Gate') {
            steps {
                // SonarQube prévient Jenkins par webhook quand l'analyse est terminée
                timeout(time: 10, unit: 'MINUTES') {
                    script {
                        def gate = waitForQualityGate()
                        if (gate.status != 'OK') {
                            // Les failles sont volontaires : on signale sans bloquer.
                            // Sur un vrai projet, remplacer unstable par error.
                            unstable("Quality Gate non respecté : ${gate.status}")
                        }
                    }
                }
            }
        }

        stage('Package') {
            steps {
                sh 'mvn -B -ntp package -DskipTests'
                // Le module vulnérable n'est pas archivé
                archiveArtifacts artifacts: '**/target/*.jar', excludes: 'security-lab/**', fingerprint: true
            }
        }
    }
}
