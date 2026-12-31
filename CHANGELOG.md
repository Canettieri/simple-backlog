# Histórico de versões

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
