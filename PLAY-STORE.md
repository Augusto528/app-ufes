# Preparo para a Play Store

Nada aqui publica o app: é o roteiro para quando o Augusto decidir publicar.

## O que já está pronto no código

- Tipo de build `loja`: `./gradlew bundleLoja` gera o `.aab` assinado com a mesma chave. O workflow "Publicar versão" já gera esse arquivo e o deixa como artefato `play-store-aab` da execução.
- A versão `loja` não procura nem instala APK sozinha (a loja atualiza) e não pede a permissão `REQUEST_INSTALL_PACKAGES`, que a política da Play não aceita para isso.
- Gmail vem DESLIGADO (`GMAIL_DISPONIVEL = false` em `NotasEmail.kt`): não entra na revisão do Google para escopos restritos. Drive (`drive.appdata`) e login são escopos não sensíveis.
- Política de privacidade pública: https://augusto528.github.io/privacidade.html
- `targetSdk` 36 e `minSdk` 26 atendem à exigência atual da Play.

## O que só o Augusto pode fazer

1. Criar a conta de desenvolvedor na Play Console (taxa única de US$ 25). Conta pessoal nova exige teste fechado com pelo menos 12 testadores por 14 dias antes de liberar a produção.
2. Na Play Console, ativar a "Assinatura de apps do Google Play" enviando a chave atual (`app-ufes-release.jks`), para que quem já tem o APK do site possa trocar pela versão da loja sem perder os dados.
3. Decidir o nome na loja. Enquanto o app usar o nome e o brasão da UFES, a Play pode pedir prova de autorização da universidade (política de falsa identidade). Para publicar antes da autorização, trocar nome e ícone.

## Ficha da loja (rascunho)

- **Nome:** UFES (ou o nome definitivo)
- **Descrição curta (até 80):** Notas, faltas, CR e matrícula do seu curso, tudo no celular e sem internet.
- **Descrição completa:**
  Organize a faculdade num lugar só. Escolha o seu curso e o app já conhece as disciplinas, os pré-requisitos e as horas do PPC.
  • Notas e avaliações com o quanto você precisa tirar no que falta
  • CR real e projetado, com simulação "e se…"
  • Faltas com aviso antes do limite de 75%
  • Montagem do horário da matrícula pela oferta do semestre
  • Obrigatórias, optativas e simulação até a formatura
  • Horas complementares, agenda de estudo, anexos por aula
  • Importa o PDF do horário e do histórico
  • Sincroniza entre aparelhos pelo seu Google Drive (opcional)
  Funciona sem internet. Seus dados ficam no aparelho; nada vai para servidor do app.
  Dados dos cursos conferidos por alunos: viu algo errado, toque em "Algo errado aqui?".
- **Categoria:** Educação. **Contato:** e-mail a definir pelo Augusto (a Play exige um).
- **Capturas:** celular (mín. 2), tablet 7" e 10" (recomendado, o app já se adapta).

## Segurança dos dados (formulário da Play)

| Pergunta | Resposta |
|---|---|
| Coleta ou compartilha dados? | Não. Nada é enviado ao desenvolvedor. |
| Dados no Google Drive | Ficam na conta do próprio usuário (pasta oculta do app); a Play não considera coleta quando o dado vai para a conta do usuário por escolha dele. |
| Criptografia em trânsito | Sim (HTTPS em todas as conexões). |
| Usuário pode pedir exclusão | Sim: desinstalar apaga do aparelho; a cópia do Drive se apaga em Gerenciar apps do Drive. |
| Anúncios | Não. |

## Classificação indicativa

Questionário IARC: sem violência, sexo, linguagem, drogas, apostas ou interação entre usuários → Livre.
