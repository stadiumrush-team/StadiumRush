// Pipeline CI de StadiumRush avec analyse de sécurité (SAST) SonarQube.
// Prérequis Jenkins : Java 21, Maven, plugin « SonarQube Scanner »
// et un serveur nommé SonarQube (voir ci/README.md).
pipeline {
    agent any

    environment {
        // Docker a peu de mémoire : on limite Maven et l'analyse
        MAVEN_OPTS = '-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1'
        SONAR_SCANNER_JAVA_OPTS = '-Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1'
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
                    script {
                        // Le scanner attend le résultat du Quality Gate et l'écrit dans sonar.log
                        def code = sh(returnStatus: true, script: '''
                            code=0
                            mvn -B -ntp -l sonar.log org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar \
                                -Dsonar.projectKey=stadiumrush -Dsonar.projectName=StadiumRush \
                                -Dsonar.qualitygate.wait=true -Dsonar.qualitygate.timeout=600 || code=$?
                            cat sonar.log
                            exit $code
                        ''')
                        // Un Quality Gate refusé est traité à l'étape suivante ; toute autre erreur arrête le build
                        if (code != 0 && !readFile('sonar.log').contains('QUALITY GATE STATUS: FAILED')) {
                            error "L'analyse SonarQube a échoué"
                        }
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                script {
                    if (readFile('sonar.log').contains('QUALITY GATE STATUS: FAILED')) {
                        // Les failles sont volontaires : on signale sans bloquer.
                        // Sur un vrai projet, remplacer unstable par error.
                        unstable('Quality Gate refusé : SonarQube a trouvé des vulnérabilités')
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
