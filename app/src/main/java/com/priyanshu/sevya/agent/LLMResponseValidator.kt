/* Adapted from tokenarc/open-jarvis (MIT); see licenses/OPEN_JARVIS_MIT and THIRD_PARTY_NOTICES.md. */
package com.priyanshu.sevya.agent

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object LLMResponseValidator {
    
    private val knownActions = setOf(
        "open_app", "tap", "tap_coords", "long_press", "type",
        "clear_type", "swipe", "scroll", "press_back", "press_home",
        "press_recents", "wait_for", "screenshot", "read_screen",
        "ai_prompt", "mcp_call", "reply_notification",
        "read_clipboard", "write_clipboard", "highlight_element", "error"
    )
    
    fun validate(rawResponse: String): ValidationResult {
        val errors = mutableListOf<String>()
        
        val clean = rawResponse
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        
        if (!clean.startsWith("[") && !clean.startsWith("{")) {
            errors.add("Response is not JSON")
            return ValidationResult(false, emptyList(), errors, false)
        }
        
        val parsed = try {
            if (clean.startsWith("{")) {
                JSONArray("[$clean]")
            } else {
                JSONArray(clean)
            }
        } catch (e: JSONException) {
            errors.add("Invalid JSON: ${e.message}")
            return ValidationResult(false, emptyList(), errors, false)
        }
        
        val actions = mutableListOf<Action>()
        
        for (i in 0 until parsed.length()) {
            val obj = try {
                parsed.getJSONObject(i)
            } catch (e: Exception) {
                errors.add("Item $i is not an object")
                continue
            }
            
            val actionType = obj.optString("action", "")
            if (actionType.isBlank()) {
                errors.add("Item $i missing 'action' field")
                continue
            }
            
            if (actionType !in knownActions) {
                errors.add("Unknown action type: $actionType — skipping")
                continue
            }
            
            try {
                actions.add(parseAction(obj))
            } catch (e: Exception) {
                // A malformed optional field (for example, a string where x/y must be
                // integers) must reject the whole plan instead of crashing the app.
                errors.add("Item $i contains an invalid field: ${e.message ?: "invalid value"}")
            }
        }
        
        // Never execute a partially repaired plan: one malformed or unknown step
        // invalidates the complete response rather than silently skipping that step.
        if (errors.isNotEmpty()) {
            return ValidationResult(false, emptyList(), errors, false)
        }
        if (actions.isEmpty()) {
            errors.add("Action plan is empty")
            return ValidationResult(false, emptyList(), errors, false)
        }
        if (actions.size > 5) {
            errors.add("Action plan exceeds the 5-step safety limit")
            return ValidationResult(false, emptyList(), errors, false)
        }

        return ValidationResult(
            isValid = true,
            actions = actions,
            errors = emptyList(),
            wasRepaired = false
        )
    }
    
    private fun parseAction(obj: JSONObject): Action {
        return Action(
            action = obj.getString("action"),
            packageName = obj.optString("package", null).takeIf { it.isNotBlank() },
            label = obj.optString("label", null).takeIf { it.isNotBlank() },
            text = obj.optString("text", null).takeIf { it.isNotBlank() },
            value = obj.optString("value", null).takeIf { it.isNotBlank() },
            hint = obj.optString("hint", null).takeIf { it.isNotBlank() },
            direction = obj.optString("direction", null).takeIf { it.isNotBlank() },
            x = if (obj.has("x")) obj.getInt("x") else null,
            y = if (obj.has("y")) obj.getInt("y") else null,
            distance = obj.optString("distance", null).takeIf { it.isNotBlank() },
            timeoutMs = obj.optLong("timeout_ms", 3000L),
            message = obj.optString("message", null).takeIf { it.isNotBlank() },
            prompt = obj.optString("prompt", null).takeIf { it.isNotBlank() },
            outputKey = obj.optString("outputKey", null).takeIf { it.isNotBlank() }
        )
    }
    
    data class ValidationResult(
        val isValid: Boolean,
        val actions: List<Action>,
        val errors: List<String>,
        val wasRepaired: Boolean
    )
}