package com.example.auth
import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import java.io.FileInputStream

object FirebaseAuth {
    private var initialized = false
    fun initialize() {
        if (initialized) return
        try {
            val serviceAccount = FileInputStream("serviceAccountKey.json")

            val options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                .build()

            FirebaseApp.initializeApp(options)
            initialized = true
            println("Firebase Admin SDK инициализирован")
        } catch (e: Exception) {
            println("Ошибка инициализации Firebase: ${e.message}")
        }
    }

    suspend fun verifyIdToken(idToken: String): String? {
        return try {
            val decodedToken = FirebaseAuth.getInstance().verifyIdToken(idToken)
            val uid = decodedToken.uid
            val email = decodedToken.email
            println("Firebase токен проверен: uid=$uid, email=$email")
            email
        } catch (e: Exception) {
            println("Ошибка проверки Firebase токена: ${e.message}")
            null
        }
    }
}