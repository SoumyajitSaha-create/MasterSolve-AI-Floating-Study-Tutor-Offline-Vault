package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.MaterialTheme

/**
 * Renders rich Markdown + LaTeX math & chemistry equations using KaTeX inside a lightweight
 * auto-sizing WebView, with a built-in client-side Unicode math beautifier fallback so even
 * offline Vault viewing NEVER shows ugly raw LaTeX tokens like \frac{a}{b}.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KaTeXMathView(
    markdownLatex: String,
    modifier: Modifier = Modifier,
    fontSizePx: Int = 14,
    inlineSvg: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val textHex = remember(colorScheme.onSurface) { colorToCssHex(colorScheme.onSurface.toArgb()) }
    val accentHex = remember(colorScheme.secondary) { colorToCssHex(colorScheme.secondary.toArgb()) }
    val primaryHex = remember(colorScheme.primary) { colorToCssHex(colorScheme.primary.toArgb()) }
    val boxBgHex = remember(colorScheme.surfaceContainerHigh) {
        colorToCssHex(colorScheme.surfaceContainerHigh.toArgb())
    }
    val borderHex = remember(colorScheme.outlineVariant) {
        colorToCssHex(colorScheme.outlineVariant.toArgb())
    }

    val htmlContent = remember(markdownLatex, inlineSvg, textHex, accentHex, primaryHex, boxBgHex, borderHex, fontSizePx) {
        buildKaTeXHtml(
            rawContent = markdownLatex,
            inlineSvg = inlineSvg,
            textHex = textHex,
            accentHex = accentHex,
            primaryHex = primaryHex,
            boxBgHex = boxBgHex,
            borderHex = borderHex,
            fontSizePx = fontSizePx
        )
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                    allowFileAccess = false
                    allowContentAccess = false
                }
            }
        },
        update = { webView ->
            if (webView.tag != htmlContent) {
                webView.tag = htmlContent
                webView.loadDataWithBaseURL(
                    "https://cdn.jsdelivr.net/",
                    htmlContent,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}

private fun colorToCssHex(argb: Int): String {
    return String.format("#%06X", 0xFFFFFF and argb)
}

private fun escapeForJsTemplate(raw: String): String {
    return raw
        .replace("\\", "\\\\")
        .replace("`", "\\`")
        .replace("${'$'}", "\\${'$'}")
        .replace("</script>", "<\\/script>")
}

private fun sanitizeInlineSvg(svg: String?): String {
    if (svg.isNullOrBlank()) return ""
    val startIdx = svg.indexOf("<svg", ignoreCase = true)
    val endIdx = svg.lastIndexOf("</svg>", ignoreCase = true)
    if (startIdx == -1 || endIdx <= startIdx) return ""
    return svg.substring(startIdx, endIdx + 6)
        .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
        .replace(Regex("(?is)<foreignObject[^>]*>.*?</foreignObject>"), "")
        .replace(Regex("(?i)\\son[a-z]+\\s*=\\s*\"[^\"]*\""), "")
        .replace(Regex("(?i)\\son[a-z]+\\s*=\\s*'[^']*'"), "")
        .replace(Regex("(?i)javascript:"), "")
        .trim()
}

private fun buildKaTeXHtml(
    rawContent: String,
    inlineSvg: String?,
    textHex: String,
    accentHex: String,
    primaryHex: String,
    boxBgHex: String,
    borderHex: String,
    fontSizePx: Int
): String {
    val jsEscaped = escapeForJsTemplate(rawContent)
    val safeSvg = sanitizeInlineSvg(inlineSvg)
    val svgSectionHtml = if (safeSvg.isNotEmpty()) {
        """<div class="svg-diagram-box">$safeSvg</div>"""
    } else {
        ""
    }
    return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0"/>
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css"/>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/mhchem.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/auto-render.min.js" onload="renderAll()"></script>
<style>
  html, body {
    margin: 0;
    padding: 0;
    background: transparent;
    color: $textHex;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    font-size: ${fontSizePx}px;
    line-height: 1.62;
    word-wrap: break-word;
    overflow-x: hidden;
  }
  p { margin: 0 0 8px 0; }
  p:last-child { margin-bottom: 0; }
  strong { color: $accentHex; font-weight: 600; }
  h3, h4 {
    color: $primaryHex;
    margin: 10px 0 4px 0;
    font-size: ${fontSizePx + 1}px;
  }
  ul, ol { margin: 4px 0 8px 0; padding-left: 18px; }
  li { margin-bottom: 4px; }
  .svg-diagram-box {
    width: 100%;
    margin: 0 0 10px 0;
    border-radius: 12px;
    overflow: hidden;
    border: 1px solid $borderHex;
    background: #0F172A;
  }
  .svg-diagram-box svg {
    width: 100%;
    height: auto;
    display: block;
  }
  .katex-display {
    overflow-x: auto;
    overflow-y: hidden;
    padding: 8px 10px;
    margin: 8px 0;
    background: $boxBgHex;
    border-left: 3px solid $primaryHex;
    border-radius: 8px;
  }
  .katex { font-size: 1.06em; }
  .math-fallback {
    font-family: "Times New Roman", Georgia, serif;
    font-style: italic;
    color: $accentHex;
  }
  code {
    background: $boxBgHex;
    border: 1px solid $borderHex;
    border-radius: 4px;
    padding: 1px 4px;
    font-family: monospace;
    font-size: 0.92em;
  }
</style>
</head>
<body>
$svgSectionHtml
<div id="content"></div>
<script>
  const RAW_INPUT = `$jsEscaped`;

  function escapeHtml(s) {
    return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }

  function formatMarkdownPreservingMath(src) {
    const mathTokens = [];
    let protectedText = src.replace(/(\$\$[\s\S]*?\$\$|\\\[[\s\S]*?\\\]|\\\([\s\S]*?\\\)|\$[^$\n]+?\$)/g, function(m) {
      const idx = mathTokens.length;
      mathTokens.push(m);
      return "%%MATH_TOKEN_" + idx + "%%";
    });

    protectedText = escapeHtml(protectedText);
    protectedText = protectedText.replace(/^###\s+(.+)$/gm, "<h4>$1</h4>");
    protectedText = protectedText.replace(/^##\s+(.+)$/gm, "<h3>$1</h3>");
    protectedText = protectedText.replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");
    protectedText = protectedText.replace(/`([^`]+)`/g, "<code>$1</code>");
    protectedText = protectedText.replace(/^\s*[-•]\s+(.+)$/gm, "<li>$1</li>");
    protectedText = protectedText.replace(/(<li>[\s\S]*?<\/li>)/g, "<ul>$1</ul>");
    protectedText = protectedText.replace(/<\/ul>\s*<ul>/g, "");
    protectedText = protectedText.replace(/\n{2,}/g, "</p><p>");
    protectedText = protectedText.replace(/\n/g, "<br/>");
    protectedText = "<p>" + protectedText + "</p>";

    mathTokens.forEach((tok, idx) => {
      protectedText = protectedText.replace("%%MATH_TOKEN_" + idx + "%%", tok);
    });
    return protectedText;
  }

  function offlineBeautifyLatex(html) {
    return html.replace(/(\$\$[\s\S]*?\$\$|\$[^$\n]+?\$|\\\[[\s\S]*?\\\]|\\\([\s\S]*?\\\))/g, function(block) {
      let expr = block.replace(/^\$\$|\$\$$|^\$|\$$|^\\\[|\\\]$|^\\\(|\\\)$/g, "");
      expr = expr.replace(/\\[dt]?frac\{([^{}]+)\}\{([^{}]+)\}/g, "($1)/($2)");
      expr = expr.replace(/\\sqrt\{([^{}]+)\}/g, "√($1)");
      expr = expr.replace(/\\text\{([^{}]+)\}/g, "$1");
      expr = expr.replace(/\\mathrm\{([^{}]+)\}/g, "$1");
      expr = expr.replace(/\\theta/g, "θ").replace(/\\alpha/g, "α").replace(/\\beta/g, "β")
        .replace(/\\gamma/g, "γ").replace(/\\Delta/g, "Δ").replace(/\\delta/g, "δ")
        .replace(/\\pi/g, "π").replace(/\\mu/g, "μ").replace(/\\lambda/g, "λ")
        .replace(/\\omega/g, "ω").replace(/\\Omega/g, "Ω").replace(/\\sigma/g, "σ")
        .replace(/\\phi/g, "φ").replace(/\\infty/g, "∞").replace(/\\times/g, "×")
        .replace(/\\cdot/g, "·").replace(/\\pm/g, "±").replace(/\\leq|\\le/g, "≤")
        .replace(/\\geq|\\ge/g, "≥").replace(/\\neq|\\ne/g, "≠").replace(/\\approx/g, "≈")
        .replace(/\\rightarrow|\\to/g, "→").replace(/\\int/g, "∫").replace(/\\sum/g, "∑")
        .replace(/\\partial/g, "∂").replace(/\\circ/g, "°").replace(/\\,/g, " ")
        .replace(/\^2/g, "²").replace(/\^3/g, "³").replace(/[{}]/g, "");
      return '<span class="math-fallback">' + expr + '</span>';
    });
  }

  function renderAll() {
    const el = document.getElementById("content");
    const formatted = formatMarkdownPreservingMath(RAW_INPUT);
    el.innerHTML = formatted;
    if (typeof renderMathInElement === "function") {
      try {
        renderMathInElement(el, {
          delimiters: [
            { left: "$$", right: "$$", display: true },
            { left: "$", right: "$", display: false },
            { left: "\\(", right: "\\)", display: false },
            { left: "\\[", right: "\\]", display: true }
          ],
          throwOnError: false,
          strict: false
        });
      } catch (e) {
        el.innerHTML = offlineBeautifyLatex(formatted);
      }
    } else {
      el.innerHTML = offlineBeautifyLatex(formatted);
    }
  }

  // Immediate offline-safe render first; KaTeX onload upgrades seamlessly when available
  renderAll();
</script>
</body>
</html>
""".trimIndent()
}
