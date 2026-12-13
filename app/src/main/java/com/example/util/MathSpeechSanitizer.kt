package com.example.util

object MathSpeechSanitizer {

    private val greekMap = listOf(
        "\\alpha" to " alpha ",
        "\\beta" to " beta ",
        "\\gamma" to " gamma ",
        "\\Gamma" to " capital gamma ",
        "\\delta" to " delta ",
        "\\Delta" to " delta ",
        "\\epsilon" to " epsilon ",
        "\\varepsilon" to " epsilon ",
        "\\zeta" to " zeta ",
        "\\eta" to " eta ",
        "\\theta" to " theta ",
        "\\Theta" to " capital theta ",
        "\\iota" to " iota ",
        "\\kappa" to " kappa ",
        "\\lambda" to " lambda ",
        "\\Lambda" to " capital lambda ",
        "\\mu" to " mu ",
        "\\nu" to " nu ",
        "\\xi" to " xi ",
        "\\pi" to " pi ",
        "\\Pi" to " capital pi ",
        "\\rho" to " rho ",
        "\\sigma" to " sigma ",
        "\\Sigma" to " summation ",
        "\\tau" to " tau ",
        "\\phi" to " phi ",
        "\\varphi" to " phi ",
        "\\Phi" to " capital phi ",
        "\\chi" to " chi ",
        "\\psi" to " psi ",
        "\\omega" to " omega ",
        "\\Omega" to " ohm "
    )

    private val symbolMap = listOf(
        "\\Rightarrow" to " implies ",
        "\\implies" to " implies ",
        "\\Leftrightarrow" to " if and only if ",
        "\\iff" to " if and only if ",
        "\\rightleftharpoons" to " is in equilibrium with ",
        "\\rightarrow" to " gives ",
        "\\to" to " approaches ",
        "\\leftarrow" to " from ",
        "\\infty" to " infinity ",
        "\\partial" to " partial derivative ",
        "\\nabla" to " del ",
        "\\cdot" to " times ",
        "\\times" to " times ",
        "\\div" to " divided by ",
        "\\pm" to " plus or minus ",
        "\\mp" to " minus or plus ",
        "\\leq" to " less than or equal to ",
        "\\le" to " less than or equal to ",
        "\\geq" to " greater than or equal to ",
        "\\ge" to " greater than or equal to ",
        "\\neq" to " not equal to ",
        "\\ne" to " not equal to ",
        "\\approx" to " approximately equal to ",
        "\\equiv" to " equivalent to ",
        "\\propto" to " proportional to ",
        "\\degree" to " degrees ",
        "\\circ" to " degrees ",
        "\\int" to " integral of ",
        "\\oint" to " closed line integral of ",
        "\\sum" to " sum of ",
        "\\prod" to " product of ",
        "\\lim" to " limit ",
        "\\sin" to " sine ",
        "\\cos" to " cosine ",
        "\\tan" to " tangent ",
        "\\cot" to " cotangent ",
        "\\sec" to " secant ",
        "\\csc" to " cosecant ",
        "\\arcsin" to " inverse sine ",
        "\\arccos" to " inverse cosine ",
        "\\arctan" to " inverse tangent ",
        "\\ln" to " natural log of ",
        "\\log" to " log of ",
        "\\exp" to " e to the power of ",
        "\\vec" to " vector ",
        "\\hat" to " unit vector ",
        "\\bar" to " average ",
        "\\overline" to " conjugate of ",
        "\\therefore" to " therefore ",
        "\\because" to " because ",
        "\\forall" to " for all ",
        "\\exists" to " there exists ",
        "\\in" to " belongs to ",
        "\\subset" to " subset of ",
        "\\cup" to " union ",
        "\\cap" to " intersection ",
        "\\left" to " ",
        "\\right" to " ",
        "\\quad" to ", ",
        "\\qquad" to ", ",
        "\\," to " ",
        "\\;" to " ",
        "\\:" to " ",
        "\\!" to ""
    )

    fun sanitizeForSpeech(rawInput: String): String {
        if (rawInput.isBlank()) return ""
        var text = rawInput

        // Remove display and inline math delimiters
        text = text.replace("$$", " ").replace("$", " ")
        text = text.replace("\\[", " ").replace("\\]", " ")
        text = text.replace("\\(", " ").replace("\\)", " ")

        // Replace \text{...}, \mathrm{...}, \mathbf{...}, \textbf{...} with inner content
        val textCommandRegex = Regex("""\\(?:text|mathrm|mathbf|textbf|mathit|operatorname|ce|pu)\{([^{}]*)\}""")
        repeat(3) {
            text = textCommandRegex.replace(text) { " ${it.groupValues[1]} " }
        }

        // Convert \frac{a}{b}, \dfrac{a}{b}, \tfrac{a}{b} -> "a divided by b"
        val fracRegex = Regex("""\\[dt]?frac\{([^{}]*)\}\{([^{}]*)\}""")
        repeat(4) {
            text = fracRegex.replace(text) { m ->
                " ${m.groupValues[1]} divided by ${m.groupValues[2]} "
            }
        }

        // Convert \sqrt[n]{x} and \sqrt{x}
        val nthRootRegex = Regex("""\\sqrt\[([^\]]*)\]\{([^{}]*)\}""")
        text = nthRootRegex.replace(text) { m ->
            " ${m.groupValues[1]}th root of ${m.groupValues[2]} "
        }
        val sqrtRegex = Regex("""\\sqrt\{([^{}]*)\}""")
        repeat(3) {
            text = sqrtRegex.replace(text) { m -> " square root of ${m.groupValues[1]} " }
        }

        // Convert exponents: ^{2} -> squared, ^{3} -> cubed, ^{n} -> to the power of n
        text = Regex("""\^\{2\}|\^2(?![0-9])""").replace(text, " squared ")
        text = Regex("""\^\{3\}|\^3(?![0-9])""").replace(text, " cubed ")
        text = Regex("""\^\{-1\}|\^-1(?![0-9])""").replace(text, " inverse ")
        text = Regex("""\^\{([^{}]*)\}""").replace(text) { " to the power of ${it.groupValues[1]} " }
        text = Regex("""\^([a-zA-Z0-9])""").replace(text) { " to the power of ${it.groupValues[1]} " }

        // Convert subscripts cleanly: _{0} -> sub 0
        text = Regex("""_\{([^{}]*)\}""").replace(text) { " sub ${it.groupValues[1]} " }
        text = Regex("""_([a-zA-Z0-9])""").replace(text) { " sub ${it.groupValues[1]} " }

        // Replace Greek letters & math operators
        greekMap.forEach { (k, v) -> text = text.replace(k, v) }
        symbolMap.forEach { (k, v) -> text = text.replace(k, v) }

        // Strip any remaining unknown LaTeX commands (\cmd)
        text = Regex("""\\[a-zA-Z]+""").replace(text, " ")

        // Strip Markdown syntax & braces
        text = text.replace(Regex("""```[a-zA-Z]*"""), " ")
        text = text.replace("```", " ")
        text = text.replace(Regex("""[#*_`~>{}]"""), " ")
        text = text.replace("=", " equals ")
        text = text.replace("+", " plus ")
        text = text.replace("->", " gives ")
        text = text.replace("=>", " implies ")
        text = text.replace("<=", " less than or equal to ")
        text = text.replace(">=", " greater than or equal to ")
        text = text.replace("!=", " not equal to ")
        text = text.replace("±", " plus or minus ")
        text = text.replace("×", " times ")
        text = text.replace("÷", " divided by ")
        text = text.replace("°", " degrees ")
        text = text.replace("π", " pi ")
        text = text.replace("θ", " theta ")
        text = text.replace("Δ", " delta ")
        text = text.replace("λ", " lambda ")
        text = text.replace("μ", " mu ")
        text = text.replace("ω", " omega ")
        text = text.replace("Ω", " ohms ")
        text = text.replace("∞", " infinity ")

        // Collapse excessive whitespace
        return text.replace(Regex("""\s+"""), " ").trim()
    }
}
