# Assinatura do APK e instalação no celular

Este guia cobre o que só você pode fazer: criar a chave de assinatura (keystore),
guardar essa chave no GitHub como *secrets* e instalar o APK no celular.

## Por que assinar

Todo APK precisa ser assinado. A assinatura é a "identidade" do app: o Android só
aceita instalar uma versão nova **por cima** da antiga (mantendo os dados) se as duas
forem assinadas pela mesma chave e o `versionCode` da nova for maior. O pipeline já
usa o número da execução do GitHub Actions como `versionCode`, então cada build é
"mais nova" que a anterior.

> **Guarde a keystore e as senhas com cuidado** (gerenciador de senhas + uma cópia
> fora do computador). Se perder a chave, não dá para atualizar o app: vai ser
> preciso desinstalar, e desinstalar apaga o banco local. Faça backup dos dados antes.

## 1. Criar a keystore (uma vez só)

Você precisa do `keytool`, que vem com qualquer JDK (ou com o Android Studio, em
`Android Studio/jbr/bin`). No terminal:

```bash
keytool -genkeypair -v \
  -keystore financas.jks \
  -alias financas \
  -keyalg RSA -keysize 4096 \
  -validity 10000
```

Ele pede uma senha e alguns dados (nome etc., pode preencher só o nome). O arquivo
`financas.jks` gerado **não** vai para o repositório (o `.gitignore` já bloqueia `*.jks`).

Com o formato padrão (PKCS12), a senha da chave é a mesma da keystore.

## 2. Converter a keystore em texto (base64)

Secrets do GitHub só guardam texto, então a keystore vai codificada em base64:

- **macOS:** `base64 -i financas.jks | pbcopy` (já copia para a área de transferência)
- **Linux:** `base64 -w0 financas.jks > financas.b64`
- **Windows (PowerShell):** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("financas.jks")) | Set-Clipboard`

## 3. Cadastrar os secrets no GitHub

No repositório: **Settings → Secrets and variables → Actions → New repository secret**.
Crie estes quatro:

| Nome                | Valor                                   |
|---------------------|-----------------------------------------|
| `KEYSTORE_BASE64`   | o texto base64 do passo 2               |
| `KEYSTORE_PASSWORD` | a senha que você digitou no `keytool`   |
| `KEY_ALIAS`         | `financas` (o `-alias` usado acima)     |
| `KEY_PASSWORD`      | a mesma senha da keystore               |

Alternativa pelo terminal, com o [GitHub CLI](https://cli.github.com/):

```bash
gh secret set KEYSTORE_BASE64 -R baquerolima/financas-mobile < financas.b64
gh secret set KEYSTORE_PASSWORD -R baquerolima/financas-mobile
gh secret set KEY_ALIAS -R baquerolima/financas-mobile --body financas
gh secret set KEY_PASSWORD -R baquerolima/financas-mobile
```

Enquanto os secrets não existirem, o pipeline gera um APK **de debug** (com aviso
amarelo no Actions). Ele instala e funciona, mas é assinado com outra chave: quando
passar para o APK release, desinstale o de debug primeiro.

## 4. Baixar o APK

Cada push dispara o workflow **Gerar APK** (aba **Actions**). Também dá para rodar à
mão em **Actions → Gerar APK → Run workflow**. Ao terminar, abra a execução e baixe
o artefato `financas-apk-N` (vem em .zip; dentro está `financas-N.apk`). Os artefatos
ficam disponíveis por 30 dias.

## 5. Instalar no celular (sideload)

1. Passe o `.apk` para o celular (Google Drive, cabo USB, ou baixe direto no navegador
   do celular logado no GitHub e extraia o .zip no app Arquivos).
2. Toque no arquivo. Na primeira vez o Android pede para **permitir instalar apps desta
   fonte** (para o app Arquivos ou o navegador): autorize.
3. O Play Protect pode avisar que o app é desconhecido; escolha instalar mesmo assim.

Com cabo e as ferramentas do Android instaladas no computador, também funciona:
`adb install -r financas-N.apk` (o `-r` atualiza mantendo os dados).

## Rodar o build no seu computador (opcional)

Com o Android Studio instalado, basta abrir a pasta do projeto. Pelo terminal:

```bash
./gradlew testDebugUnitTest assembleDebug        # APK de debug
KEYSTORE_PATH=/caminho/financas.jks KEYSTORE_PASSWORD=... \
KEY_ALIAS=financas KEY_PASSWORD=... ./gradlew assembleRelease
```
