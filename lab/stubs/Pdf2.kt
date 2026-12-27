package com.tom_roush.pdfbox.pdmodel
class PDDocument : java.io.Closeable { val numberOfPages = 0; override fun close() {}; companion object { fun load(s: java.io.InputStream) = PDDocument() } }
