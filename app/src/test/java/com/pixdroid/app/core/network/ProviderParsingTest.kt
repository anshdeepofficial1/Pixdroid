package com.pixdroid.app.core.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderParsingTest {

    @Test
    fun `succeeded task exposes output urls and timing`() {
        val result = JSONObject(
            """
            {
              "task_id": "task_123",
              "status": "succeeded",
              "output": ["https://cdn.vmodel.ai/a.png", "https://cdn.vmodel.ai/b.png"],
              "total_time": 12.5
            }
            """.trimIndent()
        )
        val task = parseProviderTask(result, "fallback")
        assertEquals("task_123", task.taskId)
        assertEquals("succeeded", task.status)
        assertEquals(2, task.output.size)
        assertEquals("https://cdn.vmodel.ai/b.png", task.output[1])
        assertNull(task.error)
        assertEquals(12.5, task.totalTime, 0.0001)
    }

    @Test
    fun `failed task keeps provider error`() {
        val result = JSONObject(
            """{"status":"failed","error":"NSFW content detected","output":[]}"""
        )
        val task = parseProviderTask(result, "fallback_id")
        assertEquals("fallback_id", task.taskId)
        assertEquals("failed", task.status)
        assertTrue(task.output.isEmpty())
        assertEquals("NSFW content detected", task.error)
    }

    @Test
    fun `null string error is treated as absent`() {
        val result = JSONObject("""{"status":"processing","error":null}""")
        assertNull(parseProviderTask(result, "id").error)
    }

    @Test
    fun `blank output entries are dropped`() {
        val result = JSONObject("""{"status":"succeeded","output":["", "https://x/y.png"]}""")
        val task = parseProviderTask(result, "id")
        assertEquals(listOf("https://x/y.png"), task.output)
    }

    @Test
    fun `missing status defaults to starting`() {
        val task = parseProviderTask(JSONObject("{}"), "id")
        assertEquals("starting", task.status)
        assertEquals("id", task.taskId)
        assertEquals(0.0, task.totalTime, 0.0)
    }
    @Test
    fun `provider status is normalized`() {
        assertEquals("succeeded", parseProviderTask(JSONObject("""{"status":"SUCCEEDED"}"""), "id").status)
    }
}
