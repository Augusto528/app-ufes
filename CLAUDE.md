# App UFES — guia rápido para o Claude

App de gestão acadêmica (notas, CR, faltas, matrícula) para Android e Windows. Código e textos em português.

## Módulos
- `nucleo/` — Kotlin JVM puro, pacote `dominio`: regras e leitores sem Android. Motores `MotorNotas`, `MotorCR`, `MotorFrequencia`; leitores de PDF/texto `LeitorHistorico`, `LeitorHorario`, `LeitorOferta`, `LeitorPlano`; `CatalogoCurso` (matriz do curso), `Matricula`, `PlanoFormatura`, `LinksUfes`.
- `app/` — Android (Compose + Room). `data/`: banco (`BancoApp`, `Entidades`, `Daos`; esquemas em `app/schemas`), importadores, sync com Drive (`Sincronizador`, `DriveApi`), Gmail. `ui/`: telas em `ui/telas/` (as maiores: `TelaDisciplina`, `TelaMaterias`, `TelaMatricula`, `TelaAjustes`).
- `desktop/` — Compose Desktop para Windows (UI própria, não compartilha telas com o Android). Compila arquivos do banco do app copiando a lista `dadosDoApp` de `desktop/build.gradle.kts`: arquivo novo em `app/.../data` usado pelo PC entra nessa lista.

## Build e testes
- Neste ambiente não há Android SDK (dl.google.com bloqueado). Android e o instalador .msi só compilam no CI.
- `nucleo` dá para testar localmente com um projeto Gradle `kotlin("jvm")` no scratchpad apontando para `nucleo/src`.
- CI: `android.yml` (PRs), `windows.yml` (PRs que mexem no PC e branches `publicar/v*`), `release.yml` (publicação).
- Robolectric roda offline (o Gradle baixa o android-all); não remover isso.
- Mudou entidade do Room? Suba `BancoApp.VERSAO`, escreva a migração e copie o esquema JSON novo do log do CI (passo "Esquema do banco versionado"), sem newline final.

## Lendo falhas do CI
Não traga o log inteiro para o contexto. Filtre:
`gh api repos/Augusto528/app-ufes/actions/jobs/<id>/logs | grep -E "FAILED|e: |error:|Exception" | head -40`

## Regras
- Testes usam notas FICTÍCIAS. Nunca pôr notas, CPF ou dados reais no repositório (ele é público).
- Segredos (chave do APK, cliente OAuth do PC) só via secrets do Actions; nunca no código.
- Ao mudar a matriz de Eng. Elétrica no código, atualizar também o JSON em `app/src/test/resources/cursos/` e o do site (`cursos/` do augusto528.github.io): o teste compara.
- Regras da UFES só de documentos oficiais publicados pela UFES.
- Publicação: branch `publicar/vX.Y.Z` + `NOTAS.md`, só com aprovação do Augusto. Depois, espelhar o APK no repo do site.

## Se você é o Claude de um colaborador
Leia `CONTRIBUTING.md` e siga: branch `func/`, `ui/`, `fix/` ou `docs/` a partir do `main`, uma entrega por PR, PR com o modelo `.github/pull_request_template.md`. Nunca push direto no `main`, nunca mexer em versionCode, versão, `NOTAS.md`, `publicar/*` ou workflows de release, nunca publicar; só o Augusto junta e publica. Sem dados pessoais, notas reais ou segredos no código ou nos testes. Rode `./gradlew :nucleo:test` quando mexer no núcleo e deixe o CI validar o resto.
