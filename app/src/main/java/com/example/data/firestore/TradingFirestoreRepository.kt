package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.model.ActiveSignalState
import com.example.model.BrokerConnectionRecord
import com.example.model.SignalOutcome
import com.example.model.TradingPreferencesRecord
import com.example.model.TradingSignalRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TradingFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user Firestore operation." }
        return uid
    }

    fun observeSignals(userId: String): Flow<List<TradingSignalRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/signals"
        emitAll(
            db.collection("users").document(uid).collection("signals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TradingSignalRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBrokerConnection(userId: String): Flow<BrokerConnectionRecord?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/brokerConnections/$ACTIVE_BROKER_DOC_ID"
        emitAll(
            db.collection("users").document(uid).collection("brokerConnections")
                .document(ACTIVE_BROKER_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BrokerConnectionRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(userId: String): Flow<TradingPreferencesRecord?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/$TRADING_PREFS_DOC_ID"
        emitAll(
            db.collection("users").document(uid).collection("settings")
                .document(TRADING_PREFS_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            TradingPreferencesRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveSignal(userId: String, signal: ActiveSignalState): Result<String> {
        var docPath = "users/$userId/signals"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("signals").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "pair" to signal.pair.symbol.take(24),
                "timeframe" to signal.timeframe.code.take(8),
                "direction" to signal.direction.name,
                "marketPrice" to signal.currentMarketPrice,
                "entryPrice" to signal.entryPrice,
                "stopLoss" to signal.stopLoss,
                "takeProfit" to signal.takeProfit,
                "riskRewardRatio" to signal.riskRewardRatio.coerceIn(0.0, 100.0),
                "confidenceScore" to signal.confidenceScore.coerceIn(0, 100).toLong(),
                "analysisMode" to signal.analysisMode.name,
                "candlestickPattern" to signal.technicals.candlestickPattern.ifBlank { "Neutral" }.take(120),
                "trendDirection" to signal.technicals.trendDirection.name,
                "reasonSummary" to signal.reasonSummary.ifBlank { "Technical confluence" }.take(1500),
                "urduSummary" to signal.explanation.urduVoiceScript.ifBlank { "مارکیٹ تجزیہ مکمل" }.take(2500),
                "whySelected" to signal.explanation.whySelected.ifBlank { signal.reasonSummary }.take(2000),
                "supportingIndicators" to signal.explanation.supportingIndicators.take(10),
                "entryRationale" to signal.explanation.entryRationale.ifBlank { "Market entry" }.take(1000),
                "slRationale" to signal.explanation.slRationale.ifBlank { "ATR stop loss" }.take(1000),
                "tpRationale" to signal.explanation.tpRationale.ifBlank { "Structure target" }.take(1000),
                "invalidationConditions" to signal.explanation.invalidationConditions.ifBlank { "Stop level breach" }.take(1000),
                "outcome" to if (signal.direction.name == "WAIT") SignalOutcome.NO_TRADE.name else SignalOutcome.PENDING.name,
                "verifiedPnlPips" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSignalOutcome(
        userId: String,
        signalId: String,
        outcome: SignalOutcome,
        pnlPips: Double
    ): Result<Unit> {
        var docPath = "users/$userId/signals/$signalId"
        return try {
            val uid = requireUserId(userId)
            require(signalId.isNotBlank()) { "Signal ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("signals").document(signalId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "outcome" to outcome.name,
                    "verifiedPnlPips" to pnlPips.coerceIn(-1000000.0, 1000000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSignal(userId: String, signalId: String): Result<Unit> {
        var docPath = "users/$userId/signals/$signalId"
        return try {
            val uid = requireUserId(userId)
            require(signalId.isNotBlank()) { "Signal ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("signals").document(signalId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveBrokerConnection(userId: String, record: BrokerConnectionRecord): Result<Unit> {
        var docPath = "users/$userId/brokerConnections/$ACTIVE_BROKER_DOC_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("brokerConnections").document(ACTIVE_BROKER_DOC_ID)
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            val sanitizedHost = record.bridgeEndpointHost.trim().take(120)
            val symbols = record.supportedSymbols.take(30)

            if (exists) {
                val updateMap = mutableMapOf<String, Any>(
                    "brokerId" to record.brokerId,
                    "brokerName" to record.brokerName.ifBlank { "Broker" }.take(80),
                    "environment" to record.environment,
                    "maskedAccountId" to record.maskedAccountId.ifBlank { "Account" }.take(40),
                    "connectionStatus" to record.connectionStatus,
                    "supportedSymbols" to symbols,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (sanitizedHost.isNotEmpty()) {
                    updateMap["bridgeEndpointHost"] = sanitizedHost
                }
                docRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "brokerId" to record.brokerId,
                    "brokerName" to record.brokerName.ifBlank { "Broker" }.take(80),
                    "environment" to record.environment,
                    "maskedAccountId" to record.maskedAccountId.ifBlank { "Account" }.take(40),
                    "connectionStatus" to record.connectionStatus,
                    "supportedSymbols" to symbols,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (sanitizedHost.isNotEmpty()) {
                    createMap["bridgeEndpointHost"] = sanitizedHost
                }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(userId: String, prefs: TradingPreferencesRecord): Result<Unit> {
        var docPath = "users/$userId/settings/$TRADING_PREFS_DOC_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("settings").document(TRADING_PREFS_DOC_ID)
            docPath = docRef.path
            val exists = docRef.get().await().exists()

            val clampedConfidence = prefs.minConfidenceThreshold.coerceIn(30L, 95L)
            val clampedLoss = prefs.maxDailyLossUsd.coerceIn(10.0, 1000000.0)
            val clampedSpeed = prefs.voiceSpeed.coerceIn(0.5, 2.0)
            val clampedVolume = prefs.voiceVolume.coerceIn(0.0, 1.0)

            if (exists) {
                docRef.update(
                    mapOf(
                        "analysisMode" to prefs.analysisMode,
                        "minConfidenceThreshold" to clampedConfidence,
                        "maxDailyLossUsd" to clampedLoss,
                        "autoTradeAuthorized" to prefs.autoTradeAuthorized,
                        "voiceEnabled" to prefs.voiceEnabled,
                        "voiceSpeed" to clampedSpeed,
                        "voiceVolume" to clampedVolume,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "analysisMode" to prefs.analysisMode,
                        "minConfidenceThreshold" to clampedConfidence,
                        "maxDailyLossUsd" to clampedLoss,
                        "autoTradeAuthorized" to prefs.autoTradeAuthorized,
                        "voiceEnabled" to prefs.voiceEnabled,
                        "voiceSpeed" to clampedSpeed,
                        "voiceVolume" to clampedVolume,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val ACTIVE_BROKER_DOC_ID = "active_broker"
        const val TRADING_PREFS_DOC_ID = "trading_prefs"
    }
}
