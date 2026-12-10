package io.github.michelelopsdev.openmutantrebirth.content

// Legge un file da src/commonMain/resources, che finisce dentro la libreria sia su Android sia sul PC.
expect fun readResourceText(name: String): String
