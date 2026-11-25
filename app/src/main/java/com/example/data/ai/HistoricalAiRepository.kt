package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.repository.HistoricalArchiveRepository
import com.example.model.EraFilter
import com.example.model.GeoLocation
import com.example.model.HistoricalReconstruction
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HistoricalAiRepo"

class HistoricalAiRepository(private val appContext: Context) {

    private val reconstructionSchema = Schema.obj(
        properties = mapOf(
            "eraLabel" to Schema.string(
                description = "Concise historical era and approximate decade, e.g. 'Early 20th Century · c. 1915'"
            ),
            "headline" to Schema.string(
                description = "Evocative archival title for this specific vantage point"
            ),
            "visualScene" to Schema.string(
                description = "Rich, grounded visual description (3-4 sentences) of what looking in this exact direction would have revealed in that era: street surfaces, architecture, transit, people, and atmosphere."
            ),
            "historicalContext" to Schema.string(
                description = "Documented local history (2-3 sentences) grounded in real urban, geographic, or regional historical records for this place."
            ),
            "architecturalClues" to Schema.array(
                items = Schema.string(),
                description = "3 concise observations linking the current surroundings or geography to its historical past"
            ),
            "confidenceNote" to Schema.string(
                description = "One transparent sentence noting which historical records/regional facts informed this reconstruction."
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reconstructionSchema
                temperature = 0.6f
            }
        )
    }

    suspend fun generateHistoricalReconstruction(
        location: GeoLocation,
        headingDegrees: Float,
        eraFilter: EraFilter,
        nearbyContextTitles: List<String>,
        cameraFrame: Bitmap?
    ): Result<HistoricalReconstruction> {
        // Verify FirebaseApp is initialized before calling Firebase.ai
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Firebase AI Logic is not yet provisioned for this build. Free a slot in your Firebase project (30-app limit) or specify another project ID to enable live Gemini reconstructions."
                )
            )
        }

        val cardinal = HistoricalArchiveRepository.cardinalDirection(headingDegrees)
        val headingLabel = "${headingDegrees.toInt()}° $cardinal"
        val eraInstruction = when (eraFilter) {
            EraFilter.ALL -> "the most historically defining past era for this location (typically late 1800s to mid-1900s)"
            else -> "the ${eraFilter.label} era"
        }

        val nearbyContextText = if (nearbyContextTitles.isNotEmpty()) {
            "Nearby documented historical landmarks: ${nearbyContextTitles.take(5).joinToString("; ")}."
        } else {
            "No direct geotagged archival photographs were found in open databases for this exact heading."
        }

        val prompt = buildString {
            appendLine("You are Flashback, an archival historian powering an augmented-reality temporal window.")
            appendLine("No direct archival photograph matched the user's exact viewpoint, so produce your best, historically grounded contextual interpretation of what stood here in $eraInstruction.")
            appendLine("Location: ${location.placeName}")
            location.streetOrDistrict?.let { appendLine("Street/District: $it") }
            location.city?.let { appendLine("City: $it") }
            location.region?.let { appendLine("Region/State: $it") }
            location.country?.let { appendLine("Country: $it") }
            appendLine("Coordinates: ${"%.5f".format(location.latitude)}, ${"%.5f".format(location.longitude)}")
            appendLine("Viewer compass heading: facing $headingLabel")
            appendLine(nearbyContextText)
            if (cameraFrame != null) {
                appendLine("An image from the user's live camera is attached. Observe visible architectural eras, street width, terrain, trees, facades, or urban form in the frame and connect them to how this exact view looked in the past.")
            }
            appendLine("Be accurate, vivid, and honest: never fabricate specific fake dates or non-existent buildings as certainties; frame inferences clearly while grounding them in real regional and urban history.")
        }

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        if (cameraFrame != null) {
                            image(cameraFrame)
                        }
                        text(prompt)
                    }
                )
            }

            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty historical record."))

            val json = JSONObject(rawJson)
            val cluesArr = json.optJSONArray("architecturalClues")
            val clues = buildList {
                if (cluesArr != null) {
                    for (i in 0 until cluesArr.length()) {
                        val item = cluesArr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }

            Result.success(
                HistoricalReconstruction(
                    eraLabel = json.optString("eraLabel", eraFilter.label),
                    headline = json.optString("headline", "Historical Reconstruction · ${location.placeName}"),
                    visualScene = json.optString("visualScene"),
                    historicalContext = json.optString("historicalContext"),
                    architecturalClues = clues,
                    confidenceNote = json.optString(
                        "confidenceNote",
                        "Synthesized from regional historical records and directional telemetry."
                    ),
                    locationLabel = location.placeName,
                    headingLabel = headingLabel
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Historical AI reconstruction timed out", e)
            Result.failure(
                IllegalStateException("Historical synthesis timed out after 60 seconds. Please try again.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Historical AI reconstruction failed", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Unable to synthesize historical reconstruction right now."
                )
            )
        }
    }
}
