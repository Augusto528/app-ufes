package br.ufes.appufes.dominio

/** Sites da UFES que o aluno usa sempre. Endereços conferidos nos links de ufes.br e biblioteca.ufes.br (dez/2026). */
object LinksUfes {
    data class Link(val nome: String, val descricao: String, val url: String)

    val todos = listOf(
        Link("Portal do Aluno", "Matrícula, notas, histórico e comprovantes", "https://aluno.ufes.br/"),
        Link("AVA (Moodle)", "Ambiente virtual das disciplinas", "https://ava.ufes.br/"),
        Link("Restaurante Universitário", "Cardápio do RU", "https://ru.ufes.br/cardapio"),
        Link("Meu Pergamum", "Empréstimos, renovação e reservas da biblioteca", "https://acervo.ufes.br/meupergamum"),
        Link("Catálogo da biblioteca", "Busca no acervo das bibliotecas", "https://acervo.ufes.br/"),
        Link("Bibliotecas digitais", "Pearson, Minha Biblioteca e outras", "https://bibliotecas-digitais.ufes.br/"),
        Link("Calendário acadêmico", "Datas oficiais da graduação (Prograd)", "https://prograd.ufes.br/calendario-academico"),
        Link("Assistência estudantil", "Portal de auxílios e cadastro (Proaeci)", "https://ae.ufes.br/usuario/login"),
        Link("Senha única", "Recuperar ou trocar a senha da UFES", "https://senha.ufes.br/"),
        Link("Site da UFES", "Notícias, editais e eventos", "https://www.ufes.br/"),
    )
}
