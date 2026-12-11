package com.pixdroid.app
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.io.File

data class GenerationOptions(val resolution:Int=2,val megapixels:Double=4.0,val steps:Int=4,val format:String="png",val aspect:String="default") {
 init { require(resolution in 0..2); require(megapixels in 0.5..4.0); require(steps>0); require(format in listOf("png","jpg")); require(aspect in listOf("default","1:1","3:2","2:3","4:3","3:4","16:9","9:16","21:9","9:21")) }
}
class VModelClient(private val token:String) {
 init { require(token.isNotBlank()) }
 private fun connection(url:String):HttpURLConnection {
  val u=URL(url)
  require(u.protocol=="https" && (u.host=="vmodel.ai" || u.host.endsWith(".vmodel.ai")))
  return (u.openConnection() as HttpURLConnection).apply {
   instanceFollowRedirects=false
   connectTimeout=30000; readTimeout=120000
   setRequestProperty("Authorization","Bearer $token")
  }
 }
 private fun request(path:String,body:JSONObject?=null):JSONObject {
  val c=connection("https://api.vmodel.ai/api/tasks/v1/"+path)
  try {
   if(body!=null){ c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))} }
   check(c.responseCode in 200..299){"Provider HTTP "+c.responseCode}
   val json=c.inputStream.bufferedReader().use{JSONObject(it.readText())}
   check(json.optInt("code")==200){"Provider rejected request"}
   return json.getJSONObject("result")
  } finally { c.disconnect() }
 }
 fun submit(sourceUrl:String,prompt:String,options:GenerationOptions,referenceUrl:String?=null):String {
  require(URL(sourceUrl).protocol=="https");require(prompt.isNotBlank())
  val input=JSONObject().put("input_image",sourceUrl).put("prompt",prompt).put("result_resolution",options.resolution).put("megapixels",options.megapixels).put("steps",options.steps).put("file_format",options.format).put("aspect_ratio",options.aspect)
  referenceUrl?.let{require(URL(it).protocol=="https");input.put("ref_image",it)}
  return request("create",JSONObject().put("version","b7eae3b3e3091ec6ce78162ccf39fea6d1fa9aaf41ec1cac375441d1cdc3997f").put("input",input)).getString("task_id")
 }
 fun status(id:String):JSONObject { require(id.matches(Regex("[A-Za-z0-9_-]+")));return request("get/"+id) }
 fun download(url:String,destination:File) {
  val c=connection(url)
  try { check(c.responseCode in 200..299){"Download HTTP "+c.responseCode};c.inputStream.use{input->destination.outputStream().use{input.copyTo(it)}} }
  catch(e:Exception){destination.delete();throw e} finally{c.disconnect()}
 }
}
