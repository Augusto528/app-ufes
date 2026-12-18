# App UFES

Aplicativo de gestão acadêmica pessoal para estudantes da UFES: disciplinas,
notas, médias, CR, frequência, horários, matrícula e lembretes, funcionando
offline. Tem versão Android e versão para Windows.

**Não é um app oficial da UFES.** Veja `NOTICE.md`.

- Baixar e ver as versões: https://augusto528.github.io/versoes.html
- Política de privacidade: https://augusto528.github.io/privacidade.html

## Estrutura

- `nucleo/` regras de cálculo (notas, CR, frequência, leitores de PDF), em Kotlin puro
- `app/` app Android (Jetpack Compose, Room)
- `desktop/` versão para PC (Compose Desktop)

Para compilar: `./gradlew :app:assembleDebug` (Android) ou `./gradlew :desktop:run` (PC).

## Dados nos testes

Os arquivos em `*/src/test/resources/` são exemplos para os testes automáticos
(trechos de histórico, horário, plano de ensino e oferta), sem nome, CPF,
matrícula ou e-mail. As notas e o CR dos testes são fictícios, e as matrículas
nos testes de e-mail também.

## Chaves

A chave que assina o APK fica só nos segredos do GitHub Actions e nunca entra
no repositório. O cliente do login Google da versão para PC (tipo "App para
computador") também vem dos segredos (`GOOGLE_PC_ID` e `GOOGLE_PC_CHAVE`) e só
entra no instalador. Compilado sem eles, o PC funciona, mas sem sincronizar
pelo Drive.

## Licença

GPL-3.0 com termos adicionais (manter a autoria, não se passar pelo app
original, não usar o nome e o ícone em versões modificadas). Veja `LICENSE`
e `NOTICE.md`.
