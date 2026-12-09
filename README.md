# financas-mobile

Aplicativo Android pessoal para controle de orçamento, offline-first.

- **Stack:** Kotlin, Jetpack Compose (Material 3), Room (SQLite local).
- **Modelo:** lançamentos em partida dobrada (conta débito e conta crédito), categoria e
  subcategoria, natureza (Renda, Despesa, Investimento, Transferência), competência
  MM/AAAA independente da data, recorrente sim/não, Pessoal/Família. Valores em centavos.
  Cartão de crédito é uma conta de passivo.

## Estrutura

```
app/src/main/java/com/baquerolima/financas/
  domain/   regras puras (competência, saldo por tipo de conta, formatação em R$)
  data/     Room: entidades, DAO, banco e repositório
  ui/       telas em Compose e ViewModels
app/schemas/  esquema do banco exportado pelo Room (para migrações)
.github/workflows/apk.yml  gera o APK a cada push
```

## Build e instalação

O GitHub Actions gera um APK release assinado a cada push. Para configurar a chave de
assinatura e instalar no celular, veja [docs/assinatura-e-instalacao.md](docs/assinatura-e-instalacao.md).

Requisitos para buildar localmente: JDK 17+ e Android SDK (o Android Studio traz os dois).
