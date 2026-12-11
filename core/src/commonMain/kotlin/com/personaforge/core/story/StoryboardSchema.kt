package com.personaforge.core.story

/**
 * JSON Schema handed to the Phase 3 `generateJson` call.
 * It mirrors the PRD §3.7 contract and the limits [StoryboardValidator] enforces.
 */
object StoryboardSchema {
    val json: String = """
{
  "type": "object",
  "required": ["title", "premise", "goal", "setting", "quests"],
  "properties": {
    "title": { "type": "string", "minLength": 1 },
    "premise": { "type": "string", "minLength": 1 },
    "goal": { "type": "string", "minLength": 1 },
    "setting": { "type": "string", "minLength": 1 },
    "quests": {
      "type": "array",
      "minItems": 1,
      "maxItems": 4,
      "items": {
        "type": "object",
        "required": [
          "title", "description", "findLocation", "keyItem", "keyItemDescription",
          "useLocation", "ability", "dc", "findSuccess", "findFail", "useSuccess"
        ],
        "properties": {
          "title": { "type": "string", "minLength": 1 },
          "description": { "type": "string", "minLength": 1 },
          "findLocation": { "type": "string", "minLength": 1 },
          "keyItem": { "type": "string", "minLength": 1 },
          "keyItemDescription": { "type": "string" },
          "useLocation": { "type": "string", "minLength": 1 },
          "ability": { "type": "string", "enum": ["STR", "DEX", "CON", "INT", "WIS", "CHA"] },
          "dc": { "type": "integer", "minimum": 6, "maximum": 24 },
          "damage": { "type": "integer", "minimum": 0 },
          "xp": { "type": "integer", "minimum": 1 },
          "gold": { "type": "integer", "minimum": 0 },
          "reward": {
            "type": "object",
            "required": ["xp", "gold"],
            "properties": {
              "xp": { "type": "integer", "minimum": 1 },
              "gold": { "type": "integer", "minimum": 0 }
            }
          },
          "findSuccess": { "type": "string", "minLength": 1 },
          "findFail": { "type": "string", "minLength": 1 },
          "useSuccess": { "type": "string", "minLength": 1 }
        },
        "additionalProperties": true
      }
    }
  },
  "additionalProperties": true
}
""".trimIndent()
}
