package com.example.util

data class ConstantItem(
    val symbol: String,
    val name: String,
    val value: String,
    val unit: String,
    val category: String
)

object ConstantsCatalog {
    val allConstants: List<ConstantItem> = listOf(
        // Physics Constants
        ConstantItem("g", "Standard Gravity", "9.80665 (≈ 9.8 or 10)", "m/s²", "Physics"),
        ConstantItem("G", "Gravitational Constant", "6.674 × 10⁻¹¹", "N·m²/kg²", "Physics"),
        ConstantItem("c", "Speed of Light in Vacuum", "2.998 × 10⁸", "m/s", "Physics"),
        ConstantItem("h", "Planck's Constant", "6.626 × 10⁻³⁴", "J·s", "Physics"),
        ConstantItem("ℏ", "Reduced Planck Constant", "1.055 × 10⁻³⁴", "J·s", "Physics"),
        ConstantItem("hc", "Photon Energy Product", "12400 eV·Å (1240 eV·nm)", "eV·nm", "Physics"),
        ConstantItem("e", "Elementary Charge", "1.602 × 10⁻¹⁹", "C", "Physics"),
        ConstantItem("ε₀", "Vacuum Permittivity", "8.854 × 10⁻¹²", "F/m", "Physics"),
        ConstantItem("1/4πε₀", "Coulomb's Constant (k)", "8.988 × 10⁹ (≈ 9 × 10⁹)", "N·m²/C²", "Physics"),
        ConstantItem("μ₀", "Vacuum Permeability", "4π × 10⁻⁷", "T·m/A", "Physics"),
        ConstantItem("mₑ", "Electron Rest Mass", "9.109 × 10⁻³¹", "kg", "Physics"),
        ConstantItem("mₚ", "Proton Rest Mass", "1.673 × 10⁻²⁷", "kg", "Physics"),
        ConstantItem("mₙ", "Neutron Rest Mass", "1.675 × 10⁻²⁷", "kg", "Physics"),
        ConstantItem("k_B", "Boltzmann Constant", "1.381 × 10⁻²³", "J/K", "Physics"),
        ConstantItem("σ", "Stefan-Boltzmann Constant", "5.670 × 10⁻⁸", "W/(m²·K⁴)", "Physics"),
        ConstantItem("b", "Wien's Displacement Constant", "2.898 × 10⁻³", "m·K", "Physics"),
        ConstantItem("R∞", "Rydberg Constant", "1.097 × 10⁷", "m⁻¹", "Physics"),
        ConstantItem("a₀", "Bohr Radius", "0.529 Å (5.29 × 10⁻¹¹ m)", "m", "Physics"),
        ConstantItem("1 u", "Atomic Mass Unit", "1.6605 × 10⁻²⁷ kg (931.5 MeV/c²)", "kg", "Physics"),

        // Chemistry Constants
        ConstantItem("R", "Universal Gas Constant", "8.314 J/(mol·K) = 0.0821 L·atm/(mol·K)", "J/(mol·K)", "Chemistry"),
        ConstantItem("N_A", "Avogadro's Number", "6.022 × 10²³", "mol⁻¹", "Chemistry"),
        ConstantItem("F", "Faraday's Constant", "96485 (≈ 96500)", "C/mol", "Chemistry"),
        ConstantItem("2.303RT/F", "Nernst Factor at 298 K", "0.0591", "V", "Chemistry"),
        ConstantItem("1 atm", "Standard Atmosphere", "1.01325 × 10⁵ Pa = 760 mmHg", "Pa", "Chemistry"),
        ConstantItem("V_m", "Molar Gas Volume (STP)", "22.4 L (at 0°C, 1 atm)", "L/mol", "Chemistry"),
        ConstantItem("K_w", "Ionic Product of Water (25°C)", "1.0 × 10⁻¹⁴", "mol²/L²", "Chemistry"),

        // Standard Atomic Weights
        ConstantItem("H", "Hydrogen", "1.008", "g/mol", "Atomic Wt"),
        ConstantItem("He", "Helium", "4.003", "g/mol", "Atomic Wt"),
        ConstantItem("C", "Carbon", "12.011", "g/mol", "Atomic Wt"),
        ConstantItem("N", "Nitrogen", "14.007", "g/mol", "Atomic Wt"),
        ConstantItem("O", "Oxygen", "15.999", "g/mol", "Atomic Wt"),
        ConstantItem("Na", "Sodium", "22.990", "g/mol", "Atomic Wt"),
        ConstantItem("Mg", "Magnesium", "24.305", "g/mol", "Atomic Wt"),
        ConstantItem("Al", "Aluminium", "26.982", "g/mol", "Atomic Wt"),
        ConstantItem("S", "Sulfur", "32.06", "g/mol", "Atomic Wt"),
        ConstantItem("Cl", "Chlorine", "35.45", "g/mol", "Atomic Wt"),
        ConstantItem("K", "Potassium", "39.098", "g/mol", "Atomic Wt"),
        ConstantItem("Ca", "Calcium", "40.078", "g/mol", "Atomic Wt"),
        ConstantItem("Fe", "Iron", "55.845", "g/mol", "Atomic Wt"),
        ConstantItem("Cu", "Copper", "63.546", "g/mol", "Atomic Wt"),
        ConstantItem("Zn", "Zinc", "65.38", "g/mol", "Atomic Wt"),
        ConstantItem("Ag", "Silver", "107.87", "g/mol", "Atomic Wt"),
        ConstantItem("I", "Iodine", "126.90", "g/mol", "Atomic Wt"),

        // Math Constants
        ConstantItem("π", "Pi", "3.14159265", "", "Math"),
        ConstantItem("e", "Euler's Number", "2.71828183", "", "Math"),
        ConstantItem("ln(2)", "Natural Log of 2", "0.6931", "", "Math"),
        ConstantItem("ln(10)", "Natural Log of 10", "2.3026", "", "Math"),
        ConstantItem("√2", "Square Root of 2", "1.4142", "", "Math"),
        ConstantItem("√3", "Square Root of 3", "1.7321", "", "Math"),
        ConstantItem("1 rad", "Radian in Degrees", "57.2958°", "deg", "Math")
    )
}
