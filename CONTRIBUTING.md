# Como contribuir

Obrigado por ajudar! Aqui só o Augusto junta PRs no `main` e publica versões.
Divisão sugerida: uma pessoa cuida de **funcionalidade** (cálculos, leitores, dados, sync) e outra de **UI/UX** (telas, layout, tablet, tema).

## Antes de começar
1. Abra ou escolha uma issue (modelos em "New issue"). Avise na issue que vai pegar, para não duplicar.
2. Crie a branch a partir do `main` atualizado: `func/<assunto>`, `ui/<assunto>`, `fix/<assunto>` ou `docs/<assunto>` (ex.: `ui/tela-materias-tablet`).
3. Faça uma entrega por PR, pequena e focada.

## Rodar e testar
- **Local:** só o módulo `nucleo` (Kotlin puro): `./gradlew :nucleo:test`. Os testes de `app` (Robolectric) e o `desktop` também rodam se você tiver o Android SDK instalado.
- **Só no CI:** compilar o Android (`assembleDebug`, `bundleLoja`) e o instalador .msi dependem do SDK e do Windows; o GitHub Actions faz isso no PR. Espere o CI ficar verde.
- Se o CI falhar, veja o log só do job que caiu e filtre: `gh api repos/Augusto528/app-ufes/actions/jobs/<id>/logs | grep -E "FAILED|e: |error:|Exception" | head -40`.
- Mudou entidade do Room? Suba `BancoApp.VERSAO`, escreva a migração e copie o esquema JSON novo do log do CI (passo "Esquema do banco versionado") para `app/schemas`, sem newline final.
- Mudança visual: anexe print no PR. Quem tem o app no celular pode baixar o APK de teste do CI (aba Actions, artefato `app-ufes-debug`, dura 3 dias).

## Abrir o PR
Use o modelo do PR e marque o checklist. Escreva em português. Peça revisão do Augusto.

## Regras de ouro
- **Nunca** commite dados pessoais: notas reais, CPF, matrícula, e-mail, histórico ou PDFs de verdade. O repositório é público. Testes usam notas **fictícias**.
- **Nunca** commite segredos (chave do APK, cliente OAuth, tokens). Eles ficam nos secrets do Actions.
- **Não mexa** em versionCode, número de versão, `NOTAS.md`, branches `publicar/*` nem nos workflows de release. Publicar é só com o Augusto.
- Regras da UFES (CR, faltas, matrícula) só de documentos oficiais publicados pela UFES; cite o link no PR.
- Matriz de Eng. Elétrica: mudou no código? Atualize também o JSON em `app/src/test/resources/cursos/` e o do site (repo augusto528.github.io); o teste compara.
- Arquivos novos em `app/.../data` usados pelo PC entram na lista `dadosDoApp` de `desktop/build.gradle.kts`.

## Quem aprova
Só o Augusto aprova e junta no `main`. O `main` é protegido: exige PR e CI verde.
