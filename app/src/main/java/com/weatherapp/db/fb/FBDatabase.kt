package com.weatherapp.db.fb

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class FBDatabase {

    private val auth = Firebase.auth
    private val db = Firebase.firestore

    val user: Flow<FBUser> = callbackFlow {
        var registration: ListenerRegistration? = null
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            registration?.remove()
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                registration = db.collection("users")
                    .document(currentUser.uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) return@addSnapshotListener
                        val fbUser = snapshot?.toObject(FBUser::class.java)
                        if (fbUser != null) {
                            trySend(fbUser)
                        }
                    }
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            registration?.remove()
            auth.removeAuthStateListener(authListener)
        }
    }

    val cities: Flow<List<FBCity>> = callbackFlow {
        var registration: ListenerRegistration? = null
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            registration?.remove()
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                registration = db.collection("users")
                    .document(currentUser.uid)
                    .collection("cities")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.e("FBDatabase", "Erro no listener de cidades: ${error.message}", error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val citiesList = snapshot.toObjects(FBCity::class.java)
                            trySend(citiesList)
                        }
                    }
            } else {
                trySend(emptyList())
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            registration?.remove()
            auth.removeAuthStateListener(authListener)
        }
    }

    fun register(user: FBUser, onComplete: ((Boolean, String?) -> Unit)? = null) {
        val currentUser = auth.currentUser ?: run {
            onComplete?.invoke(false, "Usuário não autenticado")
            return
        }
        val uid = currentUser.uid
        db.collection("users").document(uid).set(user)
            .addOnSuccessListener {
                Log.d("FBDatabase", "Usuário cadastrado no Firestore com sucesso: $uid")
                onComplete?.invoke(true, null)
            }
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao registrar usuário no Firestore: ${e.message}", e)
                onComplete?.invoke(false, e.message)
            }
    }

    fun add(city: FBCity) {
        val currentUser = auth.currentUser ?: return
        if (city.name == null) return
        val uid = currentUser.uid
        db.collection("users").document(uid).collection("cities").document(city.name!!).set(city)
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao adicionar cidade no Firestore: ${e.message}", e)
            }
    }

    fun remove(city: FBCity) {
        val currentUser = auth.currentUser ?: return
        if (city.name == null) return
        val uid = currentUser.uid
        db.collection("users").document(uid).collection("cities").document(city.name!!).delete()
            .addOnFailureListener { e ->
                Log.e("FBDatabase", "Erro ao remover cidade no Firestore: ${e.message}", e)
            }
    }

    fun update(city: FBCity) {
        if (auth.currentUser == null) throw RuntimeException("Not logged in!")
        val uid = auth.currentUser!!.uid
        val changes = mapOf("lat" to city.lat, "lng" to city.lng, "monitored" to city.monitored)
        db.collection("users").document(uid)
            .collection("cities").document(city.name!!).update(changes)
    }
}
