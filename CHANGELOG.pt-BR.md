# Histórico de versões

## 0.3.1 - 02/01/2027
- Corrige o teste gráfico do pacote Linux para verificar a versão no título da janela.
- Inclui todas as mudanças da versão 0.3.0, listadas abaixo.

## 0.3.0 - 02/01/2027
- Lista de desejos exclusiva, separada da biblioteca por padrão, com opção de exibição nas configurações e conversão para o backlog; Windows e Android 0.1.10-preview. Ordenações por nota, horas, ano de lançamento, conclusão recente e adição mais antiga.
- Ordenação alfabética A–Z no Windows e Android 0.1.9-preview, além de mais recentes e jogando primeiro; a escolha é preservada nas sessões seguintes.
- Android 0.1.8-preview: menu lateral recolhível, paleta, ícones e marcadores de capa alinhados ao Windows, biblioteca em grade, estado de sincronização no cabeçalho e detalhes em abas.
- Versão completa do executável na barra de título nativa do Windows, inclusive no ambiente de teste.
- Aviso na configuração da IGDB no Windows e Android 0.1.7-preview sobre a invalidação do Client Secret anterior ao gerar outro para o mesmo Client ID e a necessidade de atualizar todos os dispositivos.
- Rodapé com um único indicador para gravação local e sincronização, com prioridade para falhas de gravação e distinção entre biblioteca salva no PC e alterações ainda não publicadas no OneDrive.
- Mensagens específicas para credenciais IGDB inválidas, IGDB não configurada e limite de consultas durante a sincronização, com recuperação automática das inclusões pendentes.
- Indicador de sincronização no rodapé do Windows, versão no título da janela, sincronização manual ao clicar no indicador, erros de inclusões pendentes visíveis e tentativas automáticas de envio no Android 0.1.6-preview.
- Android 0.1.5-preview: busca direta na IGDB, configuração local protegida pelo Android Keystore e importação das credenciais de backup criptografado sem substituir a biblioteca. Novos jogos aparecem imediatamente no celular e aguardam sincronização com o PC.
- Classificação Pausados no Windows e Android 0.1.4-preview, com cor roxa, prioridade nas capas, filtros e estatísticas. Pode coexistir com Próximos a jogar, Adquiridos e Finalizados; incompatível com Jogando e Abandonados. Migração preserva as classificações anteriores.
- Android 0.1.3-preview: indicador de conflitos na biblioteca, comparação por campo e resolução explícita; pesquisa e inclusão via IGDB com o PC aberto, múltiplas classificações e plataformas, confirmação pela sincronização. Credenciais IGDB permanecem no PC.
- Android 0.1.2-preview: indicação discreta de falta de internet, preservação de edições e retomada automática ao reconectar.
- Sincronização experimental Windows/Android: envio automático da biblioteca, fila de edições persistente no celular e mesclagem por campo, com revisão de conflitos. Backups independentes mantidos. Android 0.1.1-preview edita jogos existentes.
- Projeto Android 0.1.0-preview em Kotlin e Jetpack Compose: conexão com OneDrive, importação de backups e consulta offline da biblioteca. Sem escrita ou sincronização bidirecional nesta etapa.
- Registro Microsoft oficial incorporado ao aplicativo: conexão ao OneDrive sem preencher ID de desenvolvedor.
- Primeira integração de backup direto com o OneDrive pessoal (Windows): autenticação Microsoft, envio manual e automático opcional para a pasta do aplicativo, independente dos backups locais.
- Campo Minhas plataformas com seleção múltipla na adição e nos detalhes, migração da plataforma pessoal anterior e registro independente da plataforma de cada conclusão. Capas, filtros e estatísticas usam as plataformas pessoais.
- Seleção de múltiplas classificações ao adicionar jogos à biblioteca, respeitando as incompatibilidades existentes e preservando as escolhas durante o registro de conclusão.

## 0.2.0 - 31/12/2026
- Tema claro opcional, com fundo creme, superfícies brancas, menu lateral branco, textos escuros e seleção azul-clara. A preferência é salva na biblioteca e incluída no backup.
- Inclusão opcional das credenciais IGDB em backups manuais e automáticos, com opções independentes, criptografia AES-256-GCM e senha. Restauração permite recuperar as credenciais ou apenas a biblioteca; backups anteriores permanecem compatíveis.
- Novos atalhos padrão: Ctrl+Z (adicionar), Ctrl+X (pesquisar), Ctrl+C (configurações) e Ctrl+V (abrir/fechar filtros), preservando as combinações já configuradas.
- Opções de inclusão de credenciais agrupadas visualmente nas configurações de backup.
- Ctrl+Z, Ctrl+Y, Ctrl+A, Ctrl+C, Ctrl+X, Ctrl+V e variantes com Shift podem ser atribuídos a ações; em campos de texto continuam com o comportamento de edição.
- Menus, filtros e indicadores seguem a prioridade Finalizado, Jogando, Abandonado, Próximos a jogar e Adquirido.
- Nova opção Deixar sem data ao registrar ou editar conclusões; contabiliza no total, sem atribuir a um mês ou ano.
- Ao retirar a última classificação, alerta antes de mover o jogo para a lixeira; a restauração exige escolher uma nova classificação.
- Corrigida a remoção da classificação Finalizado: a capa, a lista e os filtros refletem o status atual, com opção de manter ou apagar definitivamente o histórico. Se for a única classificação, permite escolher outra.
- Botão Fazer backup agora salva uma cópia manual na pasta configurada, sem diálogo e sem depender do backup automático diário.
- Contorno ao passar o mouse ou navegar com o teclado usa a cor da classificação prioritária, com opção independente nas configurações.
- Filtros em painel flutuante com animação suave, sem deslocar a biblioteca, e indicação da quantidade de filtros ativos.
- Ícone de conclusão em 100% substituído pelo Lucide Gem.
- Contorno dourado interno e brilho sutil nas capas dos jogos classificados como Jogando, com opção de desativar o destaque nas configurações.
- Capas da lixeira sem marcadores de status, favoritos ou 100%; linhas divisórias apenas entre os itens.
- Menu de contexto próprio nas capas, com classificações, favoritos, 100%, registro de nova conclusão, detalhes e envio à lixeira.
- Ordenação da biblioteca: mais recentes primeiro (padrão) ou jogando primeiro, com preferência salva localmente.
- Confirmações de envio à lixeira e exclusão definitiva agora usam janelas do próprio aplicativo, com capa e título do jogo.
- Corrigido o salvamento da plataforma jogada ao registrar uma conclusão, tanto na adição pela IGDB quanto em jogos já cadastrados.
- Menu de contexto do navegador desativado; atalhos de edição de texto continuam disponíveis.
- Versão do aplicativo exibida no rodapé, obtida automaticamente do pacote.

## 0.1.10 - 31/12/2026
- Jogando passa a ser incompatível com Abandonado e Próximos a jogar; a troca automática preserva o histórico e os outros status.
- Ordem de prioridade fixa dos dois status nas capas: Finalizado, Jogando, Abandonado, Próximo a jogar e Adquirido.
- Ícones do menu e dos status substituídos por vetores Lucide, com atribuição de licença ISC/MIT; Biblioteca com o mesmo desenho de grade e diamante de 100% preservado.
- Ícones de status e favoritos nas capas com 18 px, mantendo a margem interna.
- Gráfico de conclusões por mês com seletor de ano e contagem de todas as conclusões do histórico, incluindo repetidas.
- Conclusões com apenas o ano informado continuam no gráfico anual; anos históricos com registros também ficam disponíveis.

## 0.1.9 - 31/12/2026
- Ícones de Configurações e Jogando redesenhados, com traços mais uniformes e legíveis.
- Atalhos de teclado personalizáveis para adicionar jogos, pesquisar a biblioteca e abrir configurações (Ctrl+N, Ctrl+F e Ctrl+, por padrão).
- Captura de teclas nas configurações, prevenção de combinações duplicadas e restauração dos padrões.
- Tab preservado para navegação; Esc fecha diálogos. Atalhos simples não interrompem a digitação.
- Preferências de teclado salvas na biblioteca local e incluídas nos backups.

## 0.1.8 - 31/12/2026
- Launcher Linux x64 baseado em Electron, com AppImage e TAR.GZ e os mesmos dados, interface e funcionalidades do Windows.
- Credenciais IGDB protegidas pelo chaveiro do Linux quando disponível, ou mantidas apenas durante a sessão.
- Diálogos nativos de backup no Linux e instruções de execução no NixOS.
- Compilação e testes Linux integrados ao GitHub Actions; publicação conjunta com o pacote do Windows.

## 0.1.7 - 31/12/2026
- Ao marcar um jogo como finalizado ou adicioná-lo com esse status, confirme a data de hoje ou escolha outra data antes de salvar.
- O horário e a plataforma são opcionais. Também é possível informar apenas o ano da conclusão, caso não se lembre da data exata.
- Conclusões antigas sem data podem ser corrigidas no histórico, sem criar registros duplicados. O botão **Zerei de novo** continua registrando novas conclusões.
- Caso o WebView2 Runtime esteja ausente, o aplicativo oferece a opção de abrir a página oficial de download da Microsoft. A instalação continua sendo manual.
- O pacote portátil inclui os avisos de licença e o link para o código-fonte correspondente à versão.
- A GPL v3 permanece como licença do código original, com uma exceção específica para o SDK WebView2, documentada no NOTICE.md.

## 0.1.6 — 30/12/2026
- Mascote de controle sorridente aprovado; mesma identidade no menu, favicon e ícone do Windows.

## 0.1.5
- Primeiro símbolo de controle estilizado.

## 0.1.4
- Coração vermelho para favoritos e retorno à cor original do menu lateral.

## 0.1.3
- Revisão das cores, classificações e gráficos com a identidade visual da Cubo Mágiko.

## 0.1.2
- Janela própria via WebView2, substituindo o Edge em modo aplicativo no pacote portátil.

## 0.1.1
- Correção de ciclo de vida do serviço local e diagnóstico da inicialização.

## 0.1.0
- Primeira compilação portátil de teste para Windows x64.
- Biblioteca SQLite local, busca IGDB com credenciais do usuário, capas em cache, classificações, notas, anotações, histórico, favoritos, expansões, lixeira, estatísticas, backup e restauração.
- Interface em português e inglês; modo escuro.
