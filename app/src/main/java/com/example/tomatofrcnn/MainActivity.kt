package com.example.tomatofrcnn

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var env: OrtEnvironment
    private lateinit var session: OrtSession
    private lateinit var classes: List<String>
    private var labelOffset = 1          // label model = indeks kelas + 1 (0 = background)
    private var showThr = 0.5f           // deteksi tambahan digambar bila skor >= ini (top-1 selalu digambar)
    private val maxSide = 512f           // model dilatih/di-resize ke sisi terpanjang 512

    private val executor = Executors.newSingleThreadExecutor()
    private var cameraUri: Uri? = null

    private lateinit var btnCamera: View
    private lateinit var btnPick: View
    private lateinit var img: ImageView
    private lateinit var emptyState: View
    private lateinit var tvBadge: TextView
    private lateinit var tvResult: TextView
    private lateinit var tvResultSub: TextView
    private lateinit var tvNotice: TextView
    private lateinit var tvDetail: TextView
    private lateinit var tvConfidence: TextView
    private lateinit var barConfidence: ProgressBar
    private lateinit var groupResult: View
    private lateinit var llCandidates: android.widget.LinearLayout
    private lateinit var progressBusy: View

    // Data hasil untuk ditampilkan di kartu hasil (murni UI, tidak mempengaruhi inferensi)
    private class ResultUi(
        val empty: Boolean,
        val topClass: Int = -1,
        val topScore: Float = 0f,
        val cand: List<Pair<Int, Float>> = emptyList(),
        val areas: Int = 0,
        val lowConf: Boolean = false
    )

    private val namaIndonesia = mapOf(
        "bacterial_spot" to "Bercak bakteri (Bacterial spot)",
        "early_blight" to "Hawar daun awal (Early blight)",
        "healthy" to "Sehat (Healthy)",
        "late_blight" to "Hawar daun akhir / busuk daun (Late blight)",
        "leaf_mold" to "Jamur daun (Leaf mold)",
        "mosaic_virus" to "Virus mosaik (Mosaic virus)",
        "septoria_spot" to "Bercak septoria (Septoria leaf spot)",
        "spotted_spider_mites" to "Tungau laba-laba (Spider mites)",
        "target_spot" to "Bercak target (Target spot)",
        "yellow_leaf_curl" to "Virus keriting daun kuning (Yellow leaf curl)"
    )

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { analyze(it) }
    }

    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { analyze(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnCamera = findViewById(R.id.btnCamera)
        btnPick = findViewById(R.id.btnPick)
        img = findViewById(R.id.img)
        emptyState = findViewById(R.id.emptyState)
        tvBadge = findViewById(R.id.tvBadge)
        tvResult = findViewById(R.id.tvResult)
        tvResultSub = findViewById(R.id.tvResultSub)
        tvNotice = findViewById(R.id.tvNotice)
        tvDetail = findViewById(R.id.tvDetail)
        tvConfidence = findViewById(R.id.tvConfidence)
        barConfidence = findViewById(R.id.barConfidence)
        groupResult = findViewById(R.id.groupResult)
        llCandidates = findViewById(R.id.llCandidates)
        progressBusy = findViewById(R.id.progressBusy)

        btnPick.setOnClickListener { pickImage.launch("image/*") }
        btnCamera.setOnClickListener {
            val dir = File(cacheDir, "images").apply { mkdirs() }
            val file = File(dir, "foto_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            cameraUri = uri
            takePhoto.launch(uri)
        }

        // Muat model (95 MB) di thread terpisah supaya aplikasi tidak macet
        executor.execute {
            try {
                val meta = JSONObject(assets.open("labels.json").bufferedReader().readText())
                val arr = meta.getJSONArray("classes")
                classes = (0 until arr.length()).map { arr.getString(it) }
                labelOffset = meta.optInt("label_offset", 1)
                showThr = meta.optDouble("show_thr", 0.5).toFloat()

                env = OrtEnvironment.getEnvironment()
                val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
                session = env.createSession(assetToFile("model.onnx").absolutePath, opts)

                runOnUiThread {
                    setActionsEnabled(true)
                    showStatus("Siap. Ambil atau pilih foto daun tomat.", busy = false)
                }
            } catch (e: Throwable) {
                runOnUiThread { showStatus("Gagal memuat model: ${e.message}", busy = false, error = true) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Helper tampilan (UI saja)
    // ------------------------------------------------------------------
    private fun setActionsEnabled(on: Boolean) {
        btnCamera.isEnabled = on
        btnPick.isEnabled = on
    }

    private fun setBadge(text: String, bgRes: Int, fgRes: Int) {
        tvBadge.text = text
        tvBadge.setBackgroundResource(bgRes)
        tvBadge.setTextColor(ContextCompat.getColor(this, fgRes))
        tvBadge.visibility = View.VISIBLE
    }

    private fun showStatus(text: String, busy: Boolean, error: Boolean = false) {
        if (error) setBadge("Gagal", R.drawable.bg_badge_danger, R.color.tm_on_danger_container)
        else tvBadge.visibility = View.GONE
        tvResult.text = text
        tvResultSub.visibility = View.GONE
        tvNotice.visibility = View.GONE
        groupResult.visibility = View.GONE
        tvDetail.visibility = View.GONE
        progressBusy.visibility = if (busy) View.VISIBLE else View.GONE
    }

    private fun tint(bar: ProgressBar, colorRes: Int) {
        bar.progressTintList = ColorStateList.valueOf(ContextCompat.getColor(this, colorRes))
    }

    private fun render(r: ResultUi, ms: Long) {
        progressBusy.visibility = View.GONE
        val time = "Waktu proses: $ms ms"

        if (r.empty) {
            setBadge("Tidak terdeteksi", R.drawable.bg_badge_warn, R.color.tm_on_warn_container)
            tvResult.text = "Daun tidak terdeteksi"
            tvResultSub.visibility = View.GONE
            groupResult.visibility = View.GONE
            tvNotice.text = "Coba foto ulang: satu daun, latar polos, cahaya cukup."
            tvNotice.visibility = View.VISIBLE
            tvDetail.text = time
            tvDetail.visibility = View.VISIBLE
            return
        }

        val healthy = classes[r.topClass] == "healthy"
        val accent = when {
            r.lowConf -> R.color.tm_warn
            healthy -> R.color.tm_success
            else -> R.color.tm_danger
        }
        when {
            r.lowConf -> setBadge("Keyakinan rendah", R.drawable.bg_badge_warn, R.color.tm_on_warn_container)
            healthy -> setBadge("Sehat", R.drawable.bg_badge_success, R.color.tm_on_success_container)
            else -> setBadge("Penyakit terdeteksi", R.drawable.bg_badge_danger, R.color.tm_on_danger_container)
        }

        val full = pretty(r.topClass)
        tvResult.text = full.substringBefore(" (")
        if (full.contains(" (")) {
            tvResultSub.text = full.substringAfter(" (").removeSuffix(")")
            tvResultSub.visibility = View.VISIBLE
        } else {
            tvResultSub.visibility = View.GONE
        }

        tvConfidence.text = "${"%.1f".format(r.topScore * 100)}%"
        barConfidence.progress = (r.topScore * 1000).roundToInt().coerceIn(0, 1000)
        tint(barConfidence, accent)

        llCandidates.removeAllViews()
        r.cand.forEachIndexed { rank, (ci, sc) ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_candidate, llCandidates, false)
            row.findViewById<TextView>(R.id.tvCandName).text = "${rank + 1}. ${pretty(ci).substringBefore(" (")}"
            row.findViewById<TextView>(R.id.tvCandPct).text = "${"%.1f".format(sc * 100)}%"
            val bar = row.findViewById<ProgressBar>(R.id.barCand)
            bar.progress = (sc * 1000).roundToInt().coerceIn(0, 1000)
            tint(bar, if (rank == 0) accent else R.color.tm_text_secondary)
            llCandidates.addView(row)
        }
        groupResult.visibility = View.VISIBLE

        if (r.lowConf) {
            tvNotice.text = "Keyakinan rendah. Coba foto: satu daun, latar polos, cahaya cukup."
            tvNotice.visibility = View.VISIBLE
        } else {
            tvNotice.visibility = View.GONE
        }

        tvDetail.text = if (r.areas > 1)
            "Terdeteksi ${r.areas} area (kotak merah = paling yakin, oranye = tambahan).\n$time"
        else time
        tvDetail.visibility = View.VISIBLE
    }

    // Salin model dari assets ke penyimpanan internal (sekali saja) supaya tidak memenuhi RAM
    private fun assetToFile(name: String): File {
        val f = File(filesDir, name)
        val len = assets.openFd(name).use { it.length }
        if (!f.exists() || f.length() != len) {
            assets.open(name).use { input -> f.outputStream().use { output -> input.copyTo(output) } }
        }
        return f
    }

    private fun iou(a: FloatArray, b: FloatArray): Float {
        val iw = minOf(a[2], b[2]) - maxOf(a[0], b[0])
        val ih = minOf(a[3], b[3]) - maxOf(a[1], b[1])
        val inter = maxOf(iw, 0f) * maxOf(ih, 0f)
        val union = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - inter
        return if (union > 0f) inter / union else 0f
    }

    private fun className(k: Int): String = classes[k]
    private fun pretty(k: Int): String = namaIndonesia[classes[k]] ?: classes[k]

    private fun analyze(uri: Uri) {
        showStatus("Memproses... (bisa beberapa detik)", busy = true)
        setActionsEnabled(false)
        executor.execute {
            try {
                val t0 = System.currentTimeMillis()
                val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { dec, info, _ ->
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    dec.isMutableRequired = true
                    dec.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 1024))
                }
                val w = bmp.width
                val h = bmp.height

                // Input: RGB 0..1, bentuk [3, H, W]; sisi terpanjang 512. Normalisasi ada di dalam model.
                val s = maxSide / maxOf(w, h)
                val nw = maxOf(1, (w * s).roundToInt())
                val nh = maxOf(1, (h * s).roundToInt())
                val small = Bitmap.createScaledBitmap(bmp, nw, nh, true)
                val px = IntArray(nw * nh)
                small.getPixels(px, 0, nw, 0, 0, nw, nh)
                val plane = nw * nh
                val buf = FloatBuffer.allocate(3 * plane)
                for (c in 0..2) {
                    for (i in 0 until plane) {
                        buf.put(c * plane + i, ((px[i] shr (16 - 8 * c)) and 0xFF) / 255f)
                    }
                }

                // Keluaran: boxes [n,4] (piksel gambar masuk), labels [n] (int64), scores [n]
                val result: Triple<Array<FloatArray>, LongArray, FloatArray> =
                    OnnxTensor.createTensor(env, buf, longArrayOf(3, nh.toLong(), nw.toLong())).use { t ->
                        session.run(mapOf(session.inputNames.first() to t)).use { out ->
                            @Suppress("UNCHECKED_CAST")
                            val b = out[0].value as Array<FloatArray>
                            val l = out[1].value as LongArray
                            val sc = out[2].value as FloatArray
                            Triple(b, l, sc)
                        }
                    }
                val boxes = result.first
                val labels = result.second
                val scores = result.third

                val ui: ResultUi

                if (scores.isEmpty()) {
                    ui = ResultUi(empty = true)
                } else {
                    // NMS lintas kelas (1 daun = 1 kotak), terurut skor tertinggi dulu
                    val order = scores.indices.sortedByDescending { scores[it] }
                    val keep = ArrayList<Int>()
                    for (i in order) {
                        if (keep.none { iou(boxes[it], boxes[i]) > 0.5f }) keep.add(i)
                    }
                    val top = keep[0]
                    val show = keep.filter { it == top || scores[it] >= showThr }

                    // Kandidat kelas: skor tertinggi tiap kelas dari semua deteksi
                    val bestPerClass = FloatArray(classes.size)
                    for (i in scores.indices) {
                        val ci = (labels[i] - labelOffset).toInt()
                        if (ci in bestPerClass.indices && scores[i] > bestPerClass[ci]) bestPerClass[ci] = scores[i]
                    }
                    val cand = bestPerClass.indices.sortedByDescending { bestPerClass[it] }
                        .take(3).filter { bestPerClass[it] > 0f }

                    // Gambar bounding box: top-1 merah, deteksi tambahan oranye
                    val sx = w.toFloat() / nw
                    val sy = h.toFloat() / nh
                    val canvas = Canvas(bmp)
                    for (k in show.reversed()) {
                        val ci = (labels[k] - labelOffset).toInt()
                        if (ci !in classes.indices) continue
                        val color = if (k == top) Color.rgb(255, 59, 48) else Color.rgb(255, 152, 0)
                        val x1 = boxes[k][0] * sx
                        val y1 = boxes[k][1] * sy
                        val x2 = boxes[k][2] * sx
                        val y2 = boxes[k][3] * sy
                        val stroke = Paint().apply {
                            this.color = color
                            style = Paint.Style.STROKE
                            strokeWidth = maxOf(3f, w / 150f) * (if (k == top) 1.3f else 1f)
                            isAntiAlias = true
                        }
                        canvas.drawRect(x1, y1, x2, y2, stroke)
                        val label = "${className(ci).replace('_', ' ')} ${(scores[k] * 100).roundToInt()}%"
                        val txt = Paint().apply {
                            this.color = Color.WHITE
                            textSize = maxOf(20f, w / 24f)
                            isAntiAlias = true
                        }
                        val chip = Paint().apply { this.color = color }
                        canvas.drawRoundRect(RectF(x1, y1, x1 + txt.measureText(label) + 20f, y1 + txt.textSize + 16f), 10f, 10f, chip)
                        canvas.drawText(label, x1 + 10f, y1 + txt.textSize + 4f, txt)
                    }

                    val topClass = (labels[top] - labelOffset).toInt()
                    // Validasi indeks sama seperti sebelumnya (error ditangkap di catch bawah)
                    pretty(topClass)
                    ui = ResultUi(
                        empty = false,
                        topClass = topClass,
                        topScore = scores[top],
                        cand = cand.map { it to bestPerClass[it] },
                        areas = show.size,
                        lowConf = scores[top] < 0.5f
                    )
                }
                val elapsed = System.currentTimeMillis() - t0

                runOnUiThread {
                    img.setImageBitmap(bmp)
                    emptyState.visibility = View.GONE
                    render(ui, elapsed)
                    setActionsEnabled(true)
                }
            } catch (ex: Throwable) {
                runOnUiThread {
                    showStatus("Gagal memproses gambar: ${ex.message}", busy = false, error = true)
                    setActionsEnabled(true)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
        if (::session.isInitialized) session.close()
    }
}
