# As bibliotecas (Retrofit, OkHttp, kotlinx.serialization, Coil, Compose) já trazem
# suas próprias regras. Aqui só o que é específico do app.

# Modelos serializados (cache em disco e respostas das APIs).
-keepclassmembers @kotlinx.serialization.Serializable class br.com.paravoce.launcher.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Interfaces do Retrofit: o R8 precisa manter as assinaturas genéricas dos métodos.
-keep,allowobfuscation,allowshrinking interface br.com.paravoce.launcher.data.**.*Api
