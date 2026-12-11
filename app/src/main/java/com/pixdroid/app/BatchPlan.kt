package com.pixdroid.app

data class Source(val id: String, val width: Int, val height: Int) {
 init { require(width > 0 && height > 0) }
}
enum class Orientation { HORIZONTAL, VERTICAL }
data class Task(val sources: List<Source>, val orientation: Orientation?, val prompt: String)
object BatchPlan {
 fun create(sources: List<Source>, prompt: String, pairing: Boolean): List<Task> {
  require(prompt.isNotBlank())
  require(sources.map { it.id }.distinct().size == sources.size)
  val remaining = sources.toMutableList()
  val tasks = mutableListOf<Task>()
  while (remaining.isNotEmpty()) {
   val a = remaining.removeAt(0)
   val index = if (pairing) remaining.indexOfFirst { it.width == a.width && it.height == a.height } else -1
   if (index < 0) tasks += Task(listOf(a), null, prompt)
   else {
    val b = remaining.removeAt(index)
    val orientation = if (a.width <= a.height) Orientation.HORIZONTAL else Orientation.VERTICAL
    val panels = if (orientation == Orientation.HORIZONTAL) "LEFT and RIGHT" else "TOP and BOTTOM"
    tasks += Task(listOf(a,b), orientation, "The canvas contains two independent photographs in $panels panels. Apply this same instruction independently and completely to BOTH photographs: $prompt. Preserve panel positions and boundaries. Do not merge or exchange subjects. Neither panel should remain unedited. Return the complete canvas.")
   }
  }
  return tasks
 }
}