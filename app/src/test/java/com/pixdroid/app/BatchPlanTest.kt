package com.pixdroid.app
import org.junit.Test
import org.junit.Assert.*
class BatchPlanTest {
 @Test fun pairsAndOdd() {
  val tasks = BatchPlan.create((1..11).map { Source(it.toString(),100,200) }, "Change clothing", true)
  assertEquals(6,tasks.size)
  assertEquals(11,tasks.sumOf { it.sources.size })
  assertTrue(tasks.first().prompt.contains("BOTH"))
  assertEquals("Change clothing",tasks.last().prompt)
 }
 @Test fun incompatible() {
  assertEquals(2,BatchPlan.create(listOf(Source("a",100,200),Source("b",200,100)),"Edit",true).size)
 }
}