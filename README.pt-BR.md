<div align="center">
  <img src="app/assets/app-icon.png" alt="Logotipo do Simple Backlog" width="100">
  <h1>Simple Backlog</h1>
  <p>Sua biblioteca de jogos. Seu histórico. No seu computador.</p>
  <p><strong>Windows x64 · Linux x64 (em teste) · Android (preview)</strong> · Portátil · Versão 0.3.1 · <a href="LICENSE">GPL v3.0</a></p>
  <p><a href="https://github.com/Canettieri/simple-backlog/releases"><strong>Baixar Simple Backlog</strong></a> · <a href="README.md">English</a> · <a href="CHANGELOG.pt-BR.md">Histórico de versões</a></p>
</div>

O Simple Backlog é um aplicativo para organizar os jogos que você já zerou, está jogando ou pretende jogar. Registre seu progresso, consulte sua coleção e relembre suas experiências em uma interface focada nas capas dos jogos.

Não é necessário ter uma conta do Simple Backlog. A biblioteca fica no seu computador, sem sincronização obrigatória com a nuvem. A pesquisa por jogos utiliza a [IGDB](https://www.igdb.com/), com suas próprias credenciais de API.

![Biblioteca do Simple Backlog no tema escuro](docs/library-preview.jpg)

*Interface de demonstração com jogos e capas fictícios.*

## Funcionalidades

- **Biblioteca de jogos:** capas, pesquisa dinâmica na IGDB, metadados, filtros por plataforma, gênero, status e avaliação.
- **Progresso:** organize a coleção em Finalizados, Jogando, Pausados, Próximos a jogar, Adquiridos e Abandonados. Combine status quando fizer sentido.
- **Histórico pessoal:** confirme ou altere a data ao marcar um jogo como finalizado, registre novas conclusões, a plataforma utilizada, o tempo jogado, os favoritos e a conclusão de 100%.
- **Notas e anotações:** avaliação pessoal de 0 a 10 e espaço de texto livre com salvamento automático para impressões, dicas, macetes ou reviews.
- **Expansões:** acompanhe o progresso das DLCs e expansões dentro do jogo principal.
- **Sorteio:** escolha aleatoriamente um dos jogos que pretende jogar.
- **Estatísticas:** acompanhe conclusões, avaliações e outros indicadores da sua biblioteca.
- **Backup e lixeira:** backups automáticos, exportação, restauração e recuperação de jogos removidos.
- **Atalhos de teclado:** Ctrl+Z para adicionar jogos, Ctrl+X para pesquisar, Ctrl+C para abrir configurações e Ctrl+V para abrir ou fechar os filtros. Essas combinações preservam suas funções originais em campos de texto. Personalize em Configurações → Atalhos de teclado.
- **Idiomas:** português do Brasil e inglês. Os metadados são exibidos conforme disponibilizados pela fonte.

O Simple Backlog não é uma loja ou um launcher. Não instala nem executa jogos, não importa bibliotecas de outros serviços.

- **Lista de desejos:** separada do backlog por padrão, com exibição opcional na biblioteca. Ao adquirir um jogo desejado, ele passa para o backlog.
- **Ordenação:** por data de adição (mais recentes ou antigos), jogando primeiro, A–Z, nota, horas jogadas, ano de lançamento e conclusão recente.
- **Minhas plataformas:** registre várias plataformas por jogo.
- **OneDrive (Windows):** backup opcional e sincronização experimental com o Android, sem servidor próprio.

## Como baixar e usar

### Windows

1. Acesse a página de [Releases](https://github.com/Canettieri/simple-backlog/releases).
2. Baixe o arquivo ZIP para Windows x64 de uma das versões disponíveis.
3. Extraia todo o conteúdo para uma pasta de sua preferência.
4. Abra **Simple Backlog.exe**.

O Node.js já está incluído no pacote. O aplicativo usa o Microsoft WebView2 Runtime em uma janela própria. Se o componente estiver ausente, o aplicativo oferece a opção de abrir o [site oficial da Microsoft](https://developer.microsoft.com/microsoft-edge/webview2/) para instalá-lo. Nenhum componente é instalado automaticamente. O aplicativo ainda não possui assinatura digital. O arquivo `.sha256` disponibilizado na release permite conferir a integridade do ZIP.

### Linux x64 (em teste)

Na versão com suporte a Linux, baixe o AppImage, torne-o executável (`chmod +x SimpleBacklog-*-linux-x64.AppImage`) e execute-o. Como alternativa, extraia o TAR.GZ completo e execute `./AppRun` dentro da pasta. O Electron inclui o motor de renderização e o Node.js; não é necessário instalar WebView2. Algumas distribuições exigem bibliotecas gráficas ou FUSE.

No NixOS, use `nix-shell -p appimage-run` e depois `appimage-run ./SimpleBacklog-<versão>-linux-x64.AppImage` (substitua `<versão>` pela versão baixada). Veja a [documentação do NixOS](https://wiki.nixos.org/wiki/AppImage).

A biblioteca Linux fica em `$XDG_DATA_HOME/Simple Backlog` ou `~/.local/share/Simple Backlog`. A credencial da IGDB é protegida pelo chaveiro do Linux quando disponível; caso contrário, permanece somente em memória durante a sessão. O backup do Simple Backlog é compatível entre os sistemas. Por padrão, não inclui credenciais; a inclusão opcional é protegida por senha. Sem chaveiro seguro, a chave de backup é mantida apenas durante a sessão.

### Android (preview)

O aplicativo Android experimental requer Android 8.0 ou superior. A consulta da biblioteca funciona offline; a pesquisa usa a IGDB e as alterações são sincronizadas com o PC pelo OneDrive. Conecte a mesma conta Microsoft nos dois dispositivos e configure as mesmas credenciais da IGDB. O PC processa as alterações quando estiver aberto. Consulte [as instruções do Android](android/README.pt-BR.md) para compilar; os APKs de teste são distribuídos separadamente quando disponíveis. A interface móvel está em português nesta etapa.

### Configurar a pesquisa de jogos

Para cadastrar jogos reais, configure suas próprias credenciais da IGDB:

1. Entre na [Twitch Developer Console](https://dev.twitch.tv/console/apps) com uma conta Twitch que tenha autenticação em dois fatores.
2. Registre uma aplicação com um nome de sua escolha. Use `http://localhost` como OAuth Redirect URL e o tipo de cliente **Confidential**.
3. Nas configurações da aplicação, copie o **Client ID** e gere um **Client Secret**.
4. No Simple Backlog, acesse **Configurações → IGDB → Configurar**.
5. Informe as credenciais e selecione **Testar e salvar**.
6. Pesquise um jogo pelo nome (a partir de três caracteres), escolha o resultado e uma classificação.

A chave é protegida localmente pelo Windows. Use as mesmas credenciais em todos os dispositivos: gerar um novo Client Secret para a mesma aplicação invalida o anterior. Nunca compartilhe o Client Secret em issues, logs, mensagens ou capturas de tela. A integração não requer uma chave compartilhada nem um servidor central.

Consulte a [documentação da API IGDB](https://api-docs.igdb.com/) e a [documentação de autenticação da Twitch](https://dev.twitch.tv/docs/authentication/getting-tokens-oauth/).

Para experimentar a interface sem fazer essa configuração, execute `Abrir ambiente de teste.cmd`, incluído no ZIP. A demonstração usa uma biblioteca separada de dados fictícios.

## Seus dados e backups

A biblioteca, as notas, as avaliações, o histórico e as capas em cache são armazenados localmente. Jogos cadastrados podem ser consultados sem internet; pesquisa, novos cadastros e atualização de metadados exigem conexão.

O armazenamento fica em `%LOCALAPPDATA%\Simple Backlog\`, fora da pasta do programa. Mover a pasta do aplicativo para outro computador não transfere a biblioteca. Use **Configurações → Dados e backups** para exportar e restaurar um arquivo `.slbbackup`.

- Backup automático diário quando houver alterações, com retenção e pasta configuráveis.
- Exportação e restauração de backups do próprio aplicativo.
- Backup de segurança antes de substituir a biblioteca na restauração.
- Credenciais da IGDB excluídas por padrão. Em Configurações → Dados e backups, é possível incluí-las separadamente nos backups manuais e automáticos, protegidas por uma senha de pelo menos 12 caracteres, e restaurá-las em outro computador. Guarde essa senha: não há recuperação de senha perdida. A biblioteca pode ser restaurada sem as credenciais.

Somente as credenciais opcionais são criptografadas; os dados da biblioteca e as capas não são. Guarde os backups em um local de confiança.

## Desenvolvimento

A interface é feita com HTML, CSS e JavaScript. O backend usa Node.js 24 e SQLite, com serviço HTTP restrito ao computador local. O executável Windows usa C#/.NET Framework, Windows Forms e WebView2.

O código, os testes, a compilação local e o processo de publicação estão descritos no [guia de desenvolvimento](docs/DEVELOPMENT.md). O histórico de mudanças fica no [CHANGELOG](CHANGELOG.pt-BR.md).

## Estado do projeto

O Simple Backlog chegou à versão pública 0.3.1. A interface tem temas escuro e claro, selecionáveis nas configurações. Alguns fluxos, especialmente o uso offline em diferentes computadores e o comportamento da janela do Windows, ainda precisam de validação mais ampla.

A integração IGDB depende da disponibilidade da API e dos termos do provedor. O modelo de credenciais individuais para distribuição geral ainda precisa de validação. Metadados e capas de jogos reais pertencem aos respectivos titulares; o Simple Backlog não é afiliado à IGDB, à Twitch ou à Microsoft.

## Feedback

Encontrou um erro ou tem uma sugestão? Use as [Issues do GitHub](https://github.com/Canettieri/simple-backlog/issues). Informe a versão do aplicativo, o contexto e os passos para reproduzir o problema. Não inclua suas credenciais, dados da biblioteca ou backups ao abrir uma issue.
## Licença

O código original do Simple Backlog está disponível sob a [GNU General Public License v3.0 (GPL-3.0-only)](LICENSE), sem garantia. É permitido utilizar, estudar, modificar e redistribuir o código nos termos da GPL. Versões derivadas distribuídas devem respeitar suas condições, inclusive a disponibilização do código-fonte correspondente.

O [NOTICE.md](NOTICE.md) contém uma permissão adicional prevista na seção 7 da GPL v3, específica para a vinculação e distribuição com as bibliotecas oficiais do SDK WebView2 sob sua própria licença. O restante do código permanece sob a GPL v3.

O nome e o logotipo identificam o projeto original e não são liberados para a identidade visual de versões modificadas. Consulte [NOTICE.md](NOTICE.md) para os avisos de autoria, a política de marca e as licenças das dependências. Esses avisos não limitam as liberdades concedidas ao código pela GPL.

O ZIP das próximas versões incluirá a licença, os avisos de terceiros e uma referência ao código-fonte correspondente.
