package ai.qazsmartvision.palmdemo.enrolled

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.max

/**
 * Enrolled people on disk: palm templates, and names. 1:N search compares a
 * probe with every enrolled template using the SDK's verify.
 *
 * ```
 * palms/templates.bin  per person: ID and the SDK's template bytes for each photo
 * palms/people.json    [{id, name, enrolledAt, photos}]
 * ```
 */
internal class PalmStore(private val dir: File) {
    private val people = LinkedHashMap<String, Person>()
    /** Templates per person ID, in enrollment order. */
    private val templates = LinkedHashMap<String, MutableList<ByteArray>>()

    init {
        // Earlier versions kept a palm picture per person.
        dir.listFiles { file -> file.extension == "jpg" }?.forEach { it.delete() }
        load()
    }

    @Synchronized
    fun people(): List<Person> = people.values.toList()

    @Synchronized
    fun size(): Int = people.size

    @Synchronized
    fun get(id: String): Person? = people[id]

    /** Case-insensitive lookup by name, or null. */
    @Synchronized
    fun findByName(name: String): Person? =
        people.values.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /**
     * Enrolls a palm. A name that is already enrolled gets this photo as an extra template;
     * otherwise a new person is created.
     */
    @Synchronized
    @Throws(IOException::class)
    fun enroll(name: String, template: ByteArray): Person {
        val clean = name.trim()
        val existing = findByName(clean)
        val person = if (existing != null) {
            existing.copy(photoCount = existing.photoCount + 1)
        } else {
            ensureDir()
            Person(UUID.randomUUID().toString(), clean, System.currentTimeMillis(), 1)
        }
        templates.getOrPut(person.id) { ArrayList(1) }.add(template)
        people[person.id] = person
        save()
        return person
    }

    /**
     * 1:N search: scores the probe against every enrolled template with the SDK's verify
     * and returns up to maxResults people, highest score first. A person's score is their
     * best-matching template.
     */
    @Synchronized
    fun search(probe: ByteArray, maxResults: Int): List<Match> =
        templates.map { (id, list) ->
            Match(id, list.fold(0f) { best, template -> max(best, PalmSdk.verify(probe, template)) })
        }.sortedByDescending { it.score }.take(maxResults)

    @Synchronized
    @Throws(IOException::class)
    fun delete(id: String) {
        people.remove(id) ?: return
        templates.remove(id)
        save()
    }

    @Synchronized
    @Throws(IOException::class)
    fun clear() {
        people.clear()
        templates.clear()
        save()
    }

    private fun load() {
        val templatesFile = File(dir, "templates.bin")
        val peopleFile = File(dir, "people.json")
        if (!templatesFile.isFile || !peopleFile.isFile) return
        try {
            val loaded = readTemplates(templatesFile.readBytes(), PalmSdk.TEMPLATE_SIZE)
            val array = JSONArray(peopleFile.readText(Charsets.UTF_8))
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val id = item.getString("id")
                val list = loaded[id]
                if (list.isNullOrEmpty()) continue
                templates[id] = list
                people[id] = Person(id, item.getString("name"), item.getLong("enrolledAt"),
                    list.size)
            }
        } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException) {
                throw error
            }
            // Corrupt, or saved by a different palm model: start over.
            Log.w(TAG, "Could not load enrolled palms; starting empty.", error)
            people.clear()
            templates.clear()
        }
    }

    @Throws(IOException::class)
    private fun save() {
        ensureDir()
        val array = JSONArray()
        try {
            for (person in people.values) {
                array.put(JSONObject()
                    .put("id", person.id)
                    .put("name", person.name)
                    .put("enrolledAt", person.enrolledAt)
                    .put("photos", person.photoCount))
            }
        } catch (error: JSONException) {
            throw IOException(error)
        }
        write(File(dir, "templates.bin"), writeTemplates())
        write(File(dir, "people.json"), array.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeTemplates(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(TEMPLATES_MAGIC)
            out.writeInt(TEMPLATES_VERSION)
            out.writeInt(templates.size)
            for ((id, list) in templates) {
                out.writeUTF(id)
                out.writeInt(list.size)
                for (template in list) {
                    out.writeInt(template.size)
                    out.write(template)
                }
            }
        }
        return bytes.toByteArray()
    }

    @Throws(IOException::class)
    private fun ensureDir() {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create $dir")
    }

    private companion object {
        const val TAG = "PalmStore"
        const val TEMPLATES_MAGIC = 0x51535644 // "QSVD"
        const val TEMPLATES_VERSION = 1

        /** Throws IllegalArgumentException for templates from a different palm model. */
        @Throws(IOException::class)
        fun readTemplates(data: ByteArray, size: Int): Map<String, MutableList<ByteArray>> {
            val input = DataInputStream(ByteArrayInputStream(data))
            if (input.readInt() != TEMPLATES_MAGIC || input.readInt() != TEMPLATES_VERSION) {
                throw IOException("Unknown templates file.")
            }
            val people = input.readInt()
            val result = LinkedHashMap<String, MutableList<ByteArray>>()
            repeat(people) {
                val id = input.readUTF()
                val count = input.readInt()
                if (count < 0 || count > 10_000) throw IOException("Corrupt templates file.")
                val list = ArrayList<ByteArray>(count)
                repeat(count) {
                    val length = input.readInt()
                    if (length <= 0 || length > input.available()) throw IOException("Corrupt templates file.")
                    val template = ByteArray(length)
                    input.readFully(template)
                    require(template.size == size) { "Templates of another palm model." }
                    list.add(template)
                }
                result[id] = list
            }
            return result
        }

        /** Writes through a temporary file so a crash never leaves a half-written file. */
        @Throws(IOException::class)
        fun write(file: File, bytes: ByteArray) {
            val temp = File(file.path + ".tmp")
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (!temp.renameTo(file)) throw IOException("Could not replace $file")
        }
    }
}
