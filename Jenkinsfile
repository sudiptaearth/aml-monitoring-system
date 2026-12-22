// FD-AML CI pipeline (Phase 0 stub, case study §19).
// Implemented now: checkout, Maven build, unit tests, React tests and build.
// Phase 6 adds static analysis, dependency scan, image build/push, deploy to test, smoke tests and promotion.
pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        disableConcurrentBuilds()
    }

    tools {
        // Configure these names under Manage Jenkins > Tools.
        jdk 'jdk-21'
        maven 'maven-3'
        nodejs 'node-22'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build backend') {
            steps {
                sh 'mvn -B -ntp -DskipTests package'
            }
        }

        stage('Unit tests (backend)') {
            steps {
                sh 'mvn -B -ntp test'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Frontend tests and build') {
            steps {
                dir('frontend-react') {
                    sh 'npm ci'
                    sh 'npm run lint'
                    sh 'npm test'
                    sh 'npm run build'
                }
            }
        }

        // Placeholders for Phase 6 (scorecard section 22).
        stage('Static analysis and dependency scan') {
            steps { echo 'TODO Phase 6: SpotBugs/Checkstyle and OWASP dependency-check' }
        }
        stage('Build and push images') {
            when { branch 'main' }
            steps { echo 'TODO Phase 6: docker build, tag with commit SHA, push to private registry' }
        }
        stage('Deploy to test and smoke test') {
            when { branch 'main' }
            steps { echo 'TODO Phase 6: docker compose deploy to test host, curl /actuator/health on each service' }
        }
    }

    post {
        always {
            archiveArtifacts allowEmptyArchive: true, artifacts: '**/target/app.jar', fingerprint: true
        }
    }
}
