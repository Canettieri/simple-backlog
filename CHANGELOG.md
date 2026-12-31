# Histórico de versões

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
