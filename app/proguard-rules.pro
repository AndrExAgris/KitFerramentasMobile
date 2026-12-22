# Regras do R8 para as bibliotecas que usam reflexão ou JNI.

# dnsjava: registros e resolvedores criados por reflexão; referências opcionais a APIs que o Android não tem.
-keep class org.xbill.DNS.** { *; }
-dontwarn org.xbill.DNS.**
-dontwarn sun.net.spi.nameservice.**
-dontwarn javax.naming.**
-dontwarn com.sun.jna.**
-dontwarn lombok.**
# slf4j (usado pelo dnsjava) procura um registrador opcional que o app não inclui.
-dontwarn org.slf4j.impl.**
# Resolvedor do dnsjava para o Java 18+, que o Android não tem.
-dontwarn java.net.spi.InetAddressResolverProvider

# Tesseract4Android: a biblioteca nativa chama campos e métodos Java pelo nome.
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
-keep class cz.adaptech.tesseract4android.** { *; }

# PdfBox-Android: fontes, filtros e o BouncyCastle carregados por nome.
-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
-dontwarn com.gemalto.jp2.**
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# MapLibre: classes chamadas pelo código nativo.
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
