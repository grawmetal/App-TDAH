# Reglas para la versión final optimizada (R8).

# Los nombres de los enums se guardan como texto (base de datos, ajustes, alarmas pendientes)
# y se leen con valueOf(): no se deben renombrar.
-keepclassmembers enum app.insistente.** { *; }

# Librería oficial de las luces Glyph de Nothing: se conecta a un servicio del sistema.
-keep class com.nothing.** { *; }
-dontwarn com.nothing.**
