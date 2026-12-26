package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Paleta estrita Apple Liquid Glass escuro: preto OLED, grafite discreto, vidro transparente e branco nítido (ZERO azul)
val PureBlack = Color(0xFF000000)
val ObsidianBg = Color(0xFF040405)
val SmokedGlassDark = Color(0xFF0A0A0C)

// Manchas estáticas bem escuras e discretas em grafite, apenas para o blur ter profundidade para desfocar
val RefractionGraphiteBright = Color(0xFF1A1A1E)
val RefractionGraphiteMid = Color(0xFF131317)
val RefractionGraphiteSoft = Color(0xFF0E0E11)

// Tinta branca translúcida para o vidro: MÁXIMO 5% (0x0D = 5.1% -> usar alpha <= 0.05f, sem aparência leitosa)
val GlassTintSubtle = Color(0x05FFFFFF)   // ~2% branco
val GlassTintDefault = Color(0x08FFFFFF)  // ~3.1% branco
val GlassTintActive = Color(0x0CFFFFFF)   // ~4.7% branco (<= 5%)

// Bordas com reflexo fino de 1 px (mais visível no topo, suave nas laterais e base)
val GlassRimTopBright = Color(0xB8FFFFFF) // topo em estado ativo / botão principal
val GlassRimTopDefault = Color(0x5CFFFFFF)// topo em vidro padrão
val GlassRimTopSubtle = Color(0x2EFFFFFF) // topo em vidro discreto
val GlassRimSide = Color(0x14FFFFFF)      // laterais quase invisíveis
val GlassRimBottom = Color(0x2BFFFFFF)    // leve rebote na borda inferior
val GlassRimSoft = Color(0x24FFFFFF)      // contorno fino para campos de texto

// Refração ultra-fina interna (restrita ao perímetro de 1-2 px, nunca sobre o meio do cartão)
val GlassEdgeRefractionTop = Color(0x29FFFFFF)
val GlassEdgeRefractionBottom = Color(0x12FFFFFF)

// Textos (apenas branco nítido e variações translúcidas, nunca cinza-leitoso)
val TextWhite = Color(0xFFFFFFFF)
val TextWhiteSecondary = Color(0xCCFFFFFF) // 80% branco
val TextWhiteMuted = Color(0x7AFFFFFF)     // 48% branco
val TextOnWhite = Color(0xFF050506)

// Fundo escuro translúcido para diálogos modais
val DialogGlassBg = Color(0xEA08080A)
