package com.example.engine.slides

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import com.example.data.model.SlideElement
import com.example.data.model.SlideElementKind
import com.example.data.model.SlideLayout
import com.example.data.model.SlidePage
import com.example.data.model.SlideShapeType
import com.example.data.model.SlideTransition
import com.example.data.model.SlidesDocument
import com.example.data.model.TextAlignMode
import com.example.engine.common.XmlHelpers
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipOutputStream

object OoxmlSlidesEngine {

    private const val SLIDE_W_EMU = 9144000L // 10 inches (16:9 widescreen)
    private const val SLIDE_H_EMU = 5143500L // 5.625 inches

    fun exportPptx(doc: SlidesDocument, outputStream: OutputStream) {
        val slides = doc.slides.ifEmpty {
            listOf(SlidePage(id = UUID.randomUUID().toString()))
        }

        data class SlideMedia(val fileName: String, val bytes: ByteArray)
        val mediaList = mutableListOf<SlideMedia>()
        val slideMediaRels = mutableMapOf<Int, MutableList<Pair<String, SlideMedia>>>()

        slides.forEachIndexed { sIdx, slide ->
            val rels = mutableListOf<Pair<String, SlideMedia>>()
            slide.elements.forEach { el ->
                if (el.kind == SlideElementKind.IMAGE && !el.imagePath.isNullOrBlank()) {
                    val file = File(el.imagePath)
                    if (file.exists()) {
                        val ext = if (file.extension.lowercase() == "png") "png" else "jpeg"
                        val media = SlideMedia("slide_${sIdx + 1}_${mediaList.size + 1}.$ext", file.readBytes())
                        mediaList.add(media)
                        rels.add("rIdImg${rels.size + 2}" to media)
                    }
                }
            }
            slideMediaRels[sIdx] = rels
        }

        ZipOutputStream(outputStream).use { zos ->
            val hasPng = mediaList.any { it.fileName.endsWith(".png") }
            val hasJpeg = mediaList.any { it.fileName.endsWith(".jpeg") }

            // 1. [Content_Types].xml
            val contentTypes = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Default Extension="xml" ContentType="application/xml"/>""")
                if (hasPng) append("""<Default Extension="png" ContentType="image/png"/>""")
                if (hasJpeg) append("""<Default Extension="jpeg" ContentType="image/jpeg"/>""")
                append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
                append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
                append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
                slides.forEachIndexed { idx, _ ->
                    append("""<Override PartName="/ppt/slides/slide${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
                }
                append("</Types>")
            }
            XmlHelpers.writeZipEntry(zos, "[Content_Types].xml", contentTypes)

            // 2. _rels/.rels
            val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
            XmlHelpers.writeZipEntry(zos, "_rels/.rels", rootRels)

            // 3. ppt/_rels/presentation.xml.rels
            val presRels = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                append("""<Relationship Id="rIdMaster1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
                slides.forEachIndexed { idx, _ ->
                    append("""<Relationship Id="rIdSlide${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${idx + 1}.xml"/>""")
                }
                append("</Relationships>")
            }
            XmlHelpers.writeZipEntry(zos, "ppt/_rels/presentation.xml.rels", presRels)

            // 4. ppt/presentation.xml
            val presXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
                append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rIdMaster1"/></p:sldMasterIdLst>""")
                append("<p:sldIdLst>")
                slides.forEachIndexed { idx, _ ->
                    append("""<p:sldId id="${256 + idx}" r:id="rIdSlide${idx + 1}"/>""")
                }
                append("</p:sldIdLst>")
                append("""<p:sldSz cx="$SLIDE_W_EMU" cy="$SLIDE_H_EMU"/>""")
                append("""<p:notesSz cx="$SLIDE_H_EMU" cy="$SLIDE_W_EMU"/>""")
                append("</p:presentation>")
            }
            XmlHelpers.writeZipEntry(zos, "ppt/presentation.xml", presXml)

            // 5. Minimal SlideMaster & SlideLayout
            val masterRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""
            XmlHelpers.writeZipEntry(zos, "ppt/slideMasters/_rels/slideMaster1.xml.rels", masterRels)

            val masterXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""
            XmlHelpers.writeZipEntry(zos, "ppt/slideMasters/slideMaster1.xml", masterXml)

            val layoutRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""
            XmlHelpers.writeZipEntry(zos, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", layoutRels)

            val layoutXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""
            XmlHelpers.writeZipEntry(zos, "ppt/slideLayouts/slideLayout1.xml", layoutXml)

            // 6. Media files
            for (media in mediaList) {
                XmlHelpers.writeZipEntryBytes(zos, "ppt/media/${media.fileName}", media.bytes)
            }

            // 7. Individual Slides
            slides.forEachIndexed { sIdx, slide ->
                val rels = slideMediaRels[sIdx].orEmpty()
                val sRelsXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""")
                    for ((rId, media) in rels) {
                        append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/${media.fileName}"/>""")
                    }
                    append("</Relationships>")
                }
                XmlHelpers.writeZipEntry(zos, "ppt/slides/_rels/slide${sIdx + 1}.xml.rels", sRelsXml)

                var imgRelPointer = 0
                val slideXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
                    append("<p:cSld>")
                    val bgHex = XmlHelpers.normalizeHex(slide.backgroundColorHex, "FFFFFF")
                    append("""<p:bg><p:bgPr><a:solidFill><a:srgbClr val="$bgHex"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>""")
                    append("<p:spTree>")
                    append("<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>")

                    slide.elements.forEachIndexed { idx, el ->
                        val shapeId = idx + 2
                        val x = (el.xPercent.coerceIn(0f, 0.95f) * SLIDE_W_EMU).toLong()
                        val y = (el.yPercent.coerceIn(0f, 0.95f) * SLIDE_H_EMU).toLong()
                        val w = (el.widthPercent.coerceIn(0.05f, 1f) * SLIDE_W_EMU).toLong()
                        val h = (el.heightPercent.coerceIn(0.05f, 1f) * SLIDE_H_EMU).toLong()

                        if (el.kind == SlideElementKind.IMAGE) {
                            val rId = rels.getOrNull(imgRelPointer++)?.first
                            if (rId != null) {
                                append("<p:pic>")
                                append("<p:nvPicPr><p:cNvPr id=\"$shapeId\" name=\"Image $shapeId\"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr>")
                                append("<p:blipFill><a:blip r:embed=\"$rId\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>")
                                append("<p:spPr><a:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$w\" cy=\"$h\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr>")
                                append("</p:pic>")
                            }
                        } else {
                            val prst = when {
                                el.kind == SlideElementKind.TEXT -> "rect"
                                el.shapeType == SlideShapeType.RECTANGLE -> "rect"
                                el.shapeType == SlideShapeType.ROUNDED_RECT -> "roundRect"
                                el.shapeType == SlideShapeType.OVAL -> "ellipse"
                                el.shapeType == SlideShapeType.TRIANGLE -> "triangle"
                                el.shapeType == SlideShapeType.ARROW_RIGHT -> "rightArrow"
                                else -> "rect"
                            }
                            append("<p:sp>")
                            append("<p:nvSpPr><p:cNvPr id=\"$shapeId\" name=\"Element $shapeId\"/><p:cNvSpPr${if (el.kind == SlideElementKind.TEXT) " txBox=\"1\"" else ""}/><p:nvPr/></p:nvSpPr>")
                            append("<p:spPr><a:xfrm><a:off x=\"$x\" y=\"$y\"/><a:ext cx=\"$w\" cy=\"$h\"/></a:xfrm>")
                            append("<a:prstGeom prst=\"$prst\"><a:avLst/></a:prstGeom>")
                            if (el.kind == SlideElementKind.SHAPE) {
                                val fillHex = XmlHelpers.normalizeHex(el.fillColorHex, "2563EB")
                                val strokeHex = XmlHelpers.normalizeHex(el.strokeColorHex, "1E40AF")
                                append("<a:solidFill><a:srgbClr val=\"$fillHex\"/></a:solidFill>")
                                append("<a:ln w=\"19050\"><a:solidFill><a:srgbClr val=\"$strokeHex\"/></a:solidFill></a:ln>")
                            } else {
                                append("<a:noFill/>")
                            }
                            append("</p:spPr>")
                            append("<p:txBody><a:bodyPr wrap=\"square\"/><a:lstStyle/>")
                            val algn = when (el.align) {
                                TextAlignMode.CENTER -> "ctr"
                                TextAlignMode.END -> "r"
                                TextAlignMode.JUSTIFY -> "just"
                                TextAlignMode.START -> "l"
                            }
                            val fontSz = (el.fontSizeSp * 100).toInt().coerceIn(800, 9600)
                            val txtColor = XmlHelpers.normalizeHex(el.textColorHex, "121826")
                            val lines = el.text.split("\n")
                            for (line in lines) {
                                append("<a:p><a:pPr algn=\"$algn\"/>")
                                append("<a:r><a:rPr lang=\"uk-UA\" sz=\"$fontSz\" b=\"${if (el.bold) 1 else 0}\" i=\"${if (el.italic) 1 else 0}\">")
                                append("<a:solidFill><a:srgbClr val=\"$txtColor\"/></a:solidFill></a:rPr>")
                                append("<a:t>${XmlHelpers.escapeXml(line)}</a:t></a:r></a:p>")
                            }
                            append("</p:txBody></p:sp>")
                        }
                    }

                    append("</p:spTree></p:cSld>")
                    when (slide.transition) {
                        SlideTransition.FADE -> append("<p:transition><p:fade/></p:transition>")
                        SlideTransition.SLIDE -> append("<p:transition><p:push dir=\"l\"/></p:transition>")
                        SlideTransition.ZOOM -> append("<p:transition><p:zoom/></p:transition>")
                        SlideTransition.NONE -> {}
                    }
                    append("</p:sld>")
                }
                XmlHelpers.writeZipEntry(zos, "ppt/slides/slide${sIdx + 1}.xml", slideXml)
            }
        }
    }

    fun importPptx(title: String, inputStream: InputStream, mediaDir: File): SlidesDocument {
        val entries = XmlHelpers.readZipEntries(inputStream)
        val slideKeys = entries.keys
            .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
            .sortedBy { path ->
                path.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999
            }

        val slides = mutableListOf<SlidePage>()
        for (slidePath in slideKeys) {
            val slideFileName = slidePath.substringAfterLast("/")
            val relsPath = "ppt/slides/_rels/$slideFileName.rels"
            val relsMap = mutableMapOf<String, String>()
            entries[relsPath]?.let { relBytes ->
                val rp = Xml.newPullParser()
                rp.setInput(ByteArrayInputStream(relBytes), "UTF-8")
                var ev = rp.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && rp.name.endsWith("Relationship")) {
                        val id = rp.getAttributeValue(null, "Id")
                        val target = rp.getAttributeValue(null, "Target")
                        if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                            val clean = target.removePrefix("../").removePrefix("/")
                            relsMap[id] = if (clean.startsWith("ppt/")) clean else "ppt/$clean"
                        }
                    }
                    ev = rp.next()
                }
            }

            val bytes = entries[slidePath] ?: continue
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

            var bgHex = "#FFFFFF"
            var transition = SlideTransition.FADE
            val elements = mutableListOf<SlideElement>()

            var inBg = false
            var inSp = false
            var inPic = false
            var inLn = false
            var inRPr = false
            var isTxBox = false
            var xEmu = 914400L
            var yEmu = 914400L
            var wEmu = 5000000L
            var hEmu = 1500000L
            var prst = "rect"
            var hasFill = false
            var fillHex = "#2563EB"
            var strokeHex = "#1E40AF"
            var fontSizeSp = 20f
            var bold = false
            var italic = false
            var textColorHex = "#121826"
            var align = TextAlignMode.START
            val textBuilder = StringBuilder()
            var paragraphCount = 0
            var picEmbedId: String? = null

            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name ?: ""
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        when (tag) {
                            "p:bg" -> inBg = true
                            "p:fade" -> transition = SlideTransition.FADE
                            "p:push" -> transition = SlideTransition.SLIDE
                            "p:zoom" -> transition = SlideTransition.ZOOM
                            "p:sp" -> {
                                inSp = true; isTxBox = false; hasFill = false
                                xEmu = 914400L; yEmu = 914400L; wEmu = 5000000L; hEmu = 1500000L
                                prst = "rect"; fillHex = "#2563EB"; strokeHex = "#1E40AF"
                                fontSizeSp = 20f; bold = false; italic = false
                                textColorHex = "#121826"; align = TextAlignMode.START
                                textBuilder.clear(); paragraphCount = 0
                            }
                            "p:pic" -> {
                                inPic = true; picEmbedId = null
                                xEmu = 914400L; yEmu = 914400L; wEmu = 3500000L; hEmu = 2500000L
                            }
                            "p:cNvSpPr" -> if (inSp) {
                                isTxBox = parser.getAttributeValue(null, "txBox") == "1"
                            }
                            "a:off" -> if (inSp || inPic) {
                                xEmu = parser.getAttributeValue(null, "x")?.toLongOrNull() ?: xEmu
                                yEmu = parser.getAttributeValue(null, "y")?.toLongOrNull() ?: yEmu
                            }
                            "a:ext" -> if (inSp || inPic) {
                                wEmu = parser.getAttributeValue(null, "cx")?.toLongOrNull() ?: wEmu
                                hEmu = parser.getAttributeValue(null, "cy")?.toLongOrNull() ?: hEmu
                            }
                            "a:prstGeom" -> if (inSp) {
                                prst = parser.getAttributeValue(null, "prst") ?: "rect"
                            }
                            "a:ln" -> if (inSp) inLn = true
                            "a:rPr" -> if (inSp) {
                                inRPr = true
                                parser.getAttributeValue(null, "sz")?.toFloatOrNull()?.let {
                                    fontSizeSp = (it / 100f).coerceIn(10f, 56f)
                                }
                                if (parser.getAttributeValue(null, "b") == "1") bold = true
                                if (parser.getAttributeValue(null, "i") == "1") italic = true
                            }
                            "a:p" -> if (inSp) {
                                if (paragraphCount > 0) textBuilder.append("\n")
                                paragraphCount++
                            }
                            "a:pPr" -> if (inSp) {
                                align = when (parser.getAttributeValue(null, "algn")) {
                                    "ctr" -> TextAlignMode.CENTER
                                    "r" -> TextAlignMode.END
                                    "just" -> TextAlignMode.JUSTIFY
                                    else -> TextAlignMode.START
                                }
                            }
                            "a:srgbClr" -> {
                                val v = parser.getAttributeValue(null, "val")
                                if (!v.isNullOrBlank() && v.length == 6) {
                                    when {
                                        inBg -> bgHex = "#$v"
                                        inRPr -> textColorHex = "#$v"
                                        inLn -> strokeHex = "#$v"
                                        inSp -> { hasFill = true; fillHex = "#$v" }
                                    }
                                }
                            }
                            "a:blip" -> if (inPic) {
                                picEmbedId = parser.getAttributeValue(null, "r:embed")
                            }
                            "a:t" -> if (inSp) {
                                textBuilder.append(parser.nextText())
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (tag) {
                            "p:bg" -> inBg = false
                            "a:ln" -> inLn = false
                            "a:rPr" -> inRPr = false
                            "p:pic" -> if (inPic) {
                                val target = picEmbedId?.let { relsMap[it] }
                                val imgBytes = target?.let { entries[it] }
                                if (imgBytes != null) {
                                    mediaDir.mkdirs()
                                    val file = File(mediaDir, "pptx_${UUID.randomUUID()}.png")
                                    file.writeBytes(imgBytes)
                                    elements.add(
                                        SlideElement(
                                            id = UUID.randomUUID().toString(),
                                            kind = SlideElementKind.IMAGE,
                                            xPercent = (xEmu.toFloat() / SLIDE_W_EMU).coerceIn(0f, 0.9f),
                                            yPercent = (yEmu.toFloat() / SLIDE_H_EMU).coerceIn(0f, 0.9f),
                                            widthPercent = (wEmu.toFloat() / SLIDE_W_EMU).coerceIn(0.1f, 1f),
                                            heightPercent = (hEmu.toFloat() / SLIDE_H_EMU).coerceIn(0.1f, 1f),
                                            imagePath = file.absolutePath
                                        )
                                    )
                                }
                                inPic = false
                            }
                            "p:sp" -> if (inSp) {
                                val kind = if (isTxBox || !hasFill) SlideElementKind.TEXT else SlideElementKind.SHAPE
                                val shapeType = when (prst) {
                                    "roundRect" -> SlideShapeType.ROUNDED_RECT
                                    "ellipse" -> SlideShapeType.OVAL
                                    "triangle" -> SlideShapeType.TRIANGLE
                                    "rightArrow" -> SlideShapeType.ARROW_RIGHT
                                    else -> SlideShapeType.RECTANGLE
                                }
                                elements.add(
                                    SlideElement(
                                        id = UUID.randomUUID().toString(),
                                        kind = kind,
                                        xPercent = (xEmu.toFloat() / SLIDE_W_EMU).coerceIn(0f, 0.9f),
                                        yPercent = (yEmu.toFloat() / SLIDE_H_EMU).coerceIn(0f, 0.9f),
                                        widthPercent = (wEmu.toFloat() / SLIDE_W_EMU).coerceIn(0.1f, 1f),
                                        heightPercent = (hEmu.toFloat() / SLIDE_H_EMU).coerceIn(0.08f, 1f),
                                        text = textBuilder.toString(),
                                        fontSizeSp = fontSizeSp,
                                        bold = bold,
                                        italic = italic,
                                        textColorHex = textColorHex,
                                        align = align,
                                        shapeType = shapeType,
                                        fillColorHex = fillHex,
                                        strokeColorHex = strokeHex
                                    )
                                )
                                inSp = false
                            }
                        }
                    }
                }
                ev = parser.next()
            }
            slides.add(
                SlidePage(
                    id = UUID.randomUUID().toString(),
                    layout = SlideLayout.BLANK,
                    backgroundColorHex = bgHex,
                    transition = transition,
                    elements = elements
                )
            )
        }
        if (slides.isEmpty()) {
            slides.add(SlidePage(id = UUID.randomUUID().toString()))
        }
        return SlidesDocument(title = title, slides = slides)
    }

    fun exportPdf(doc: SlidesDocument, outputStream: OutputStream) {
        val pdf = PdfDocument()
        val pageW = 960
        val pageH = 540
        doc.slides.forEachIndexed { idx, slide ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(XmlHelpers.parseColorSafe(slide.backgroundColorHex, Color.WHITE))

            for (el in slide.elements) {
                val left = el.xPercent * pageW
                val top = el.yPercent * pageH
                val w = el.widthPercent * pageW
                val h = el.heightPercent * pageH
                val rect = RectF(left, top, left + w, top + h)

                when (el.kind) {
                    SlideElementKind.IMAGE -> {
                        val bmp = el.imagePath?.let { BitmapFactory.decodeFile(it) }
                        if (bmp != null) {
                            canvas.drawBitmap(bmp, null, rect, null)
                        }
                    }
                    SlideElementKind.SHAPE -> {
                        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = XmlHelpers.parseColorSafe(el.fillColorHex, Color.parseColor("#2563EB"))
                            style = Paint.Style.FILL
                        }
                        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = XmlHelpers.parseColorSafe(el.strokeColorHex, Color.parseColor("#1E40AF"))
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                        }
                        when (el.shapeType) {
                            SlideShapeType.RECTANGLE -> {
                                canvas.drawRect(rect, fillPaint)
                                canvas.drawRect(rect, strokePaint)
                            }
                            SlideShapeType.ROUNDED_RECT -> {
                                canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
                                canvas.drawRoundRect(rect, 18f, 18f, strokePaint)
                            }
                            SlideShapeType.OVAL -> {
                                canvas.drawOval(rect, fillPaint)
                                canvas.drawOval(rect, strokePaint)
                            }
                            SlideShapeType.TRIANGLE -> {
                                val path = Path().apply {
                                    moveTo(rect.centerX(), rect.top)
                                    lineTo(rect.right, rect.bottom)
                                    lineTo(rect.left, rect.bottom)
                                    close()
                                }
                                canvas.drawPath(path, fillPaint)
                                canvas.drawPath(path, strokePaint)
                            }
                            SlideShapeType.ARROW_RIGHT -> {
                                val path = Path().apply {
                                    val midY = rect.centerY()
                                    val headX = rect.left + rect.width() * 0.65f
                                    moveTo(rect.left, rect.top + rect.height() * 0.28f)
                                    lineTo(headX, rect.top + rect.height() * 0.28f)
                                    lineTo(headX, rect.top)
                                    lineTo(rect.right, midY)
                                    lineTo(headX, rect.bottom)
                                    lineTo(headX, rect.bottom - rect.height() * 0.28f)
                                    lineTo(rect.left, rect.bottom - rect.height() * 0.28f)
                                    close()
                                }
                                canvas.drawPath(path, fillPaint)
                                canvas.drawPath(path, strokePaint)
                            }
                        }
                    }
                    SlideElementKind.TEXT -> {}
                }

                if (el.kind != SlideElementKind.IMAGE && el.text.isNotEmpty()) {
                    val styleFlags = when {
                        el.bold && el.italic -> Typeface.BOLD_ITALIC
                        el.bold -> Typeface.BOLD
                        el.italic -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = XmlHelpers.parseColorSafe(el.textColorHex, Color.parseColor("#121826"))
                        textSize = el.fontSizeSp * 1.15f
                        typeface = Typeface.create(Typeface.SANS_SERIF, styleFlags)
                    }
                    val layoutAlign = when (el.align) {
                        TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
                        TextAlignMode.END -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder
                        .obtain(el.text, 0, el.text.length, textPaint, w.toInt().coerceAtLeast(24))
                        .setAlignment(layoutAlign)
                        .build()
                    canvas.save()
                    val textTop = if (el.kind == SlideElementKind.SHAPE) {
                        rect.centerY() - layout.height / 2f
                    } else rect.top + 6f
                    canvas.translate(rect.left + 6f, textTop.coerceAtLeast(rect.top))
                    layout.draw(canvas)
                    canvas.restore()
                }
            }
            pdf.finishPage(page)
        }
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
