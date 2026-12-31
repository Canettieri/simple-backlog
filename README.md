# Simple Backlog

## Versão portátil de teste (Windows x64)

A versão empacotada está em `dist/SimpleBacklog-0.1.6-preview-win-x64/`. Feche o aplicativo anterior e abra `Simple Backlog.exe` dentro dessa pasta. O ZIP de mesmo nome permite transportar o conjunto; extraia-o por inteiro. Não exige instalar Node.js e usa o WebView2 Runtime dentro de uma janela própria e componentes do Windows. A biblioteca permanece no perfil local da conta Windows e não é copiada para o pacote. Para transferência de dados, exporte e restaure um backup.

Compilação local reproduzível: `.\packaging\build.ps1 (PowerShell)` (em uma pasta de saída sem compilação anterior). O script valida os checksums do runtime oficial e da licença, compila o lançador, executa um autoteste em memória e gera o ZIP com checksums. Os 19 testes automatizados do backend passaram. O funcionamento interativo do novo executável e o uso offline precisam de validação pelo usuário. A compilação não é assinada e ainda não é uma distribuição pública.


## Etapa atual: integração IGDB

Feche a versão anterior e abra `Simple Backlog.exe` na pasta da versão em `dist/`. O atalho abre a versão portátil com Node.js incluído e WebView2 em janela própria, com serviço HTTP restrito ao computador (loopback e token de sessão). Os atalhos de desenvolvimento com Edge ficam em `scripts/`.

A **biblioteca real começa vazia**. Os jogos fictícios e alterações da etapa anterior continuam no atalho `scripts/Abrir ambiente de teste.cmd`; o protótipo visual original permanece em `prototype/index.html`.

## Configurar o acesso individual à IGDB

1. Crie ou entre na sua conta Twitch e ative a autenticação em dois fatores.
2. Acesse https://dev.twitch.tv/console/apps e registre uma aplicação com nome de sua escolha (ex.: Simple Backlog - seu nome).
3. Use `http://localhost` como OAuth Redirect URL e selecione o tipo de cliente **Confidential**. Se a interface pedir categoria, escolha a categoria apropriada ao aplicativo.
4. Abra o gerenciamento da aplicação, copie o Client ID e gere um Client Secret.
5. No Simple Backlog, abra Configurações > IGDB > Configurar (ou Adicionar jogo na biblioteca vazia). Informe os dois valores e clique em Testar e salvar. Não envie o segredo por conversa, e-mail ou print.
6. Pesquise um jogo pelo nome (pelo menos três caracteres), escolha o resultado e a classificação, e adicione-o. As capas incluídas são baixadas para uso offline.

O app testa o acesso por meio de sua camada de serviço local, guarda as credenciais criptografadas com Windows DPAPI (usuário atual), obtém um token de aplicação em memória e o renova conforme necessário. A API usa as credenciais da própria aplicação registrada por você. Não há credencial compartilhada, cadastro de conta do Simple Backlog, servidor remoto ou envio de avaliações, notas e histórico para a IGDB. A pesquisa consulta a fonte online; as informações do jogo são salvas localmente. A IGDB documenta o cache local, mas a adequação do fluxo BYOK para distribuição pública deve ser validada antes do lançamento geral.

Documentação da fonte e autenticação: https://api-docs.igdb.com/ e https://dev.twitch.tv/docs/authentication/getting-tokens-oauth/.

## Dados

- Biblioteca real: `%LOCALAPPDATA%\Simple Backlog\library\biblioteca.sqlite`
- Capas reais: `%LOCALAPPDATA%\Simple Backlog\library\covers\`
- Credenciais protegidas: `%LOCALAPPDATA%\Simple Backlog\library\igdb.credentials.enc` (não serão incluídas nos backups).
- Biblioteca fictícia: `%LOCALAPPDATA%\Simple Backlog\demo\biblioteca.sqlite`

Esses arquivos ficam fora da pasta de projeto no OneDrive. Desconectar a IGDB remove somente as credenciais e preserva jogos, capas e dados pessoais. Metadados e capas já cadastrados podem ser consultados offline. Metadados ficam no idioma disponibilizado pela fonte; não há tradução automática. Campos indisponíveis permanecem ocultos. Capturas, trailers e fontes complementares ainda não foram implementados.

## Testes

- `node --test tests/store.test.cjs tests/http.test.cjs tests/igdb.test.cjs`: persistência, integridade, HTTP, autenticação e mídia via respostas simuladas, cache de capas, atualização sem perda de informações pessoais e DPAPI real com dados fictícios.
- `tests/online-ui.html`: tela de credenciais, busca dinâmica, descarte de resultados obsoletos, cadastro real simulado, atualização e desconexão.
- `tests/ui.html`: fluxos de persistência na interface com adaptador simulado. Protótipo aprovado preservado.
- **A chamada à API real precisa ser validada com as credenciais do usuário**, pois não foram fornecidas e a rede é restrita no ambiente de desenvolvimento.

Próximas etapas: validar acesso online real, completar detalhes do catálogo conforme dados retornados, backup e restauração, distribuição Windows final. Veja `REQUISITOS.md`.

## Backups e restauração (etapa atual)

Em Configurações > Dados e backups:
- Backup automático diário quando a biblioteca foi alterada, enquanto o aplicativo está aberto e na próxima abertura. Ativo por padrão; retenção de 10 arquivos automáticos, ajustável de 1 a 50.
- Pasta de destino configurável pelo seletor de pastas do Windows. O destino padrão da biblioteca real é `%LOCALAPPDATA%\Simple Backlog\library\backups`.
- Exportar backup abre o seletor de arquivo do Windows e cria um único arquivo `.slbbackup` versionado. Ele contém uma cópia consistente do SQLite, as capas referenciadas pela biblioteca e as preferências de backup, com verificação SHA-256 para cada entrada. O conteúdo não é criptografado; mantenha o arquivo em local confiável. Credenciais da IGDB e arquivos de perfil do Edge nunca são incluídos.
- Restaurar backup substitui a biblioteca do ambiente correspondente, após confirmação e validação do formato, checksums, esquema SQLite, modo e capas. Uma cópia de segurança da biblioteca anterior é criada em `%LOCALAPPDATA%\Simple Backlog\library\safety-backups` (ou na pasta correspondente do ambiente de teste). A pasta de destino de backup permanece a configuração local da instalação; idioma e preferências de backup são recuperados. Backups automáticos antigos são removidos conforme retenção; exportações manuais e cópias de segurança pré-restauração não são excluídas pela rotina.
- O aplicativo mantém dados e capas offline. A restauração em outro computador não requer as credenciais para consultar os jogos já cadastrados; a pesquisa e atualização online exigem configurar novamente a API.

Validação: `node --test tests/backup.test.cjs tests/backup-http.test.cjs` verifica cópia íntegra, restauração entre instalações, rejeição de corrupção/modo incorreto, retenção e rotas HTTP. `tests/backup-ui.html` usa seletores simulados para verificar os fluxos de interface. Os seletores nativos do Windows tiveram sintaxe validada, mas o uso interativo precisa ser aprovado pelo usuário no Windows normal. A integração real IGDB foi aprovada pelo usuário; consulta offline no computador do usuário ainda não testada.

Correção 0.1.1: perfil temporário isolado do Edge, tolerância à transferência do processo da janela e sinal autenticado de interface ativa. Diagnóstico de abertura em launch.log, na pasta de dados local. Testes de ciclo de vida e autenticação aprovados; teste visual no Windows real pendente.

Correção 0.1.2: janela Windows Forms com WebView2 e perfil de dados local dedicado, sem abrir o navegador ao iniciar. SSO, autofill e salvamento de senhas desativados; links oficiais abrem externamente apenas por clique. O host espera as gravações da interface, encerra o Node por pipe e aguarda o backup. O SDK 1.0.2903.40 (.nupkg na raiz) é validado pelo SHA-256 e as DLLs originais assinadas da Microsoft são incluídas com licença e avisos. 19 testes do backend e autoteste do runtime aprovados; abertura visual e comportamento do PIN ainda serão validados no Windows do usuário.

Versão 0.1.3: revisão de identidade visual utilizando a paleta Cubo Mágiko aprovada. Menu azul-marinho, ações principais azuis, status e indicadores em turquesa/amarelo/coral, gráficos com cores distintas. A estrutura e os dados foram mantidos. Validação visual em 1440x960 com dados fictícios (biblioteca, detalhes, estatísticas); 44 verificações de interface, 19 testes backend e autoteste do pacote aprovados.

Versão 0.1.4: menu lateral retorna à cor original #151B27; coração de favoritos em vermelho no menu, nas capas e nos detalhes, com amarelo mantido nas notas e no diamante de 100%. Demais cores, funcionalidade e dados preservados. 19 testes backend e autoteste do pacote aprovados.

Versão 0.1.5: símbolo original de controle estilizado, usando azul-marinho, turquesa, creme, amarelo e coral. O mesmo desenho é usado no menu, favicon e ícone Windows em sete tamanhos. Sem alteração nos dados ou funcionalidades. 19 testes de backend e autoteste do pacote aprovados.

Versão 0.1.6: mascote de controle sorridente aprovado por Paulo, sem sombra lateral, corpo branco-creme, direcional azul e três botões compactos amarelo, coral e turquesa. Exatamente a composição escolhida, com transparência e sete tamanhos de ícone Windows. Nenhuma alteração de dados ou funções. 19 testes backend e autoteste do pacote aprovados.

## Publicação automática (GitHub Actions)

O workflow `.github/workflows/release.yml` é executado quando uma tag de versão é enviada ao GitHub. Exemplos: `v0.1.6-preview`, `v0.2.0-beta.1`, `v1.0.0`. Ele baixa as dependências oficiais fixadas por checksum, executa todos os testes automatizados do backend, compila o pacote x64, executa o autoteste do executável e publica o ZIP e seu SHA-256. Tags com sufixo são pré-releases. O repositório e as releases continuam privados.

Para publicar a partir de um clone Git atualizado:

```powershell
git tag v0.1.6-preview
git push origin v0.1.6-preview
```

Também é possível iniciar o workflow em Actions > Release Windows x64 > Run workflow, selecionando main e informando uma nova tag. Nesse caso, a tag é criada na publicação, após a compilação e os testes.

Para desenvolvimento local, `VERSION` define a versão padrão do pacote. O workflow utiliza a tag em vez desse valor. O comando `./packaging/build.ps1 -Version 0.2.0-beta.1` gera um pacote local com uma versão explícita. O diretório de destino pode ser alterado com `-OutputDirectory`. Os pacotes já existentes não são sobrescritos. A biblioteca do usuário e suas credenciais não integram o pacote.

Os atalhos auxiliares de teste e desenvolvimento ficam em `scripts/`. Para abrir o protótipo, use `prototype/index.html`. Para usar a versão portátil, extraia o ZIP e abra o executável diretamente.