# NEXUS Music 1.0.1

Aplicativo Android independente, Java nativo + AndroidX Media3. Visual escuro e verde, busca por faixa/artista, player com controles na notificação, favoritos, downloads internos e reprodução offline. Sem root, Shizuku, publicidade própria ou backend próprio.

## Uso
- Buscar: iTunes Brasil, com MusicBrainz como fallback, sem chave. Resultados de descoberta têm links para a fonte e pesquisa YouTube, sem áudio nem download. Resultados de áudio autorizado: Wikimedia Commons e Jamendo opcional. O catálogo mostra somente os arquivos de áudio e as licenças identificadas pelo filtro. Jamendo permite reprodução das faixas disponíveis e download apenas quando a API informa `audiodownload_allowed=true` e licença Creative Commons.
- Ajustes: para ampliar o catálogo, obtenha um Client ID em https://developer.jamendo.com/ e salve no aparelho; não publique credenciais no repositório. Sem chave, descoberta iTunes/MusicBrainz e áudio Commons.
- Buscar no YouTube: abre a pesquisa no aplicativo/navegador externo. Não baixa nem extrai áudio do YouTube. Nenhum catálogo integrado garante todas as músicas comerciais.
- Baixar: salva o arquivo original disponível, sem recodificar (Jamendo MP3 VBR de boa qualidade; Commons conforme a fonte). Limite de 100 MiB por arquivo. Mantenha o app aberto até aparecer a confirmação. Não há downloads em segundo plano persistentes.
- Offline: reproduz a cópia privada local; Tocar tudo cria uma fila. Importar áudio permite selecionar arquivos próprios do aparelho via seletor do Android. Desinstalar ou limpar os dados do app apaga downloads e favoritos. Remover download exclui a cópia privada. Os créditos e links das fontes ficam acessíveis nas faixas do catálogo.
- Player: AndroidX Media3, foco de áudio e pausa ao desconectar fones, sessão de mídia para controle com tela bloqueada. Serviço de mídia enquanto reproduz; sem serviço permanente para otimização de RAM. Não promete qualidade acima da fonte nem consumo fixo de memória.

## GitHub Actions
1. Crie um repositório separado (sugestão `Nexus-Music`).
2. Envie os arquivos extraídos, inclusive `.github/workflows/build-apk.yml`.
3. Actions → Build Nexus Music APK → Run workflow (também executa no push).
4. Após sucesso, baixe `Nexus-Music-1.0.1` em Artifacts e extraia `app-debug.apk`.

Java 17, Gradle 8.7, AGP 8.5.2, SDK 34, minSdk 26, Media3 1.4.1. O workflow instala Gradle e SDK, roda os testes e compila com lint. APK de debug; assinaturas de runners diferentes podem exigir reinstalação. Não há APK pronto neste ZIP.

## Verificação
`bash tests/run.sh` executa 12 testes de política de URLs e autorização. Testados localmente. Build Android completa e testes de busca ao vivo, download, reprodução e tela bloqueada ainda pendentes. Dependências de APIs externas, licenças e disponibilidade de rede podem afetar os resultados. Use arquivos e músicas para os quais você tem autorização. Referências: https://developer.jamendo.com/v3.0/tracks ; https://www.mediawiki.org/wiki/API:Imageinfo ; https://www.youtube.com/t/terms
