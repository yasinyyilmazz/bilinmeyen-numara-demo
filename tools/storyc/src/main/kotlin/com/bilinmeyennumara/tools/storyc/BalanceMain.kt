package com.bilinmeyennumara.tools.storyc

import java.io.File

/** `./gradlew :tools:storyc:denge`: denge simülasyonunu çalıştırıp raporu [args] (varsayılan docs/denge.md) yazar (H6). */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "docs/denge.md")
    out.writeText(balanceReport(), Charsets.UTF_8)
    println("denge: ${out.path}")
}
