# Simple Backlog para Android

Versão experimental (0.1.10-preview), em Kotlin e Jetpack Compose. Android 8.0 ou superior.

## Escopo

- Lista de desejos exclusiva, exibição opcional na biblioteca e cinco novos modos de ordenação.

- Conexão com conta Microsoft pessoal por código do dispositivo, usando o mesmo registro do Windows. Em um futuro passo, substituir o código por autenticação nativa via navegador (PKCE/MSAL).
- Download do backup mais recente pelo nome e atualização manual, com leitura de biblioteca e capas offline.
- Importação local de arquivo .slbbackup, validação de manifesto e SHA-256, abertura SQLite somente para leitura e atualização transacional da referência local.
- Busca, classificações, favoritos, lixeira, detalhes, plataformas, notas, horas, histórico, expansões e estatísticas básicas; tema claro/escuro.
- O token de renovação é criptografado com Android Keystore. As credenciais IGDB são armazenadas separadamente, criptografadas com Android Keystore, e podem ser importadas explicitamente de um backup protegido com senha sem restaurar a biblioteca.
- Edição de jogos existentes, fila persistente e sincronização automática com o Windows (um PC principal). O PC processa as edições enquanto está aberto. Backups manuais/automáticos permanecem separados. O Android sinaliza conflitos no cabeçalho e nos jogos e permite escolher valores por campo.

- Pesquisa e inclusão via IGDB com várias classificações e plataformas. A busca consulta a IGDB diretamente no celular, mesmo com o PC desligado. Novos jogos aparecem imediatamente na biblioteca local; a inclusão é enviada ao OneDrive imediatamente quando possível, com novas tentativas automáticas, e fica na fila até o PC confirmar e publicar a biblioteca. Os detalhes de jogos novos podem ser editados após a confirmação do PC.

- Classificação Pausados disponível nas listas, filtros, edição, adição e estatísticas; compatível com Próximos a jogar, Finalizados e Adquiridos.

## Compilar

Abra a pasta android como projeto no Android Studio, com SDK 37 instalado e o JDK integrado. Use Build > Generate App Bundles or APKs > Generate APKs, ou execute na pasta android:

    $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
    .\gradlew.bat assembleDebug

O APK de teste, após compilação bem-sucedida, será gerado em app/build/outputs/apk/debug/app-debug.apk.

## Roteiro de validação

1. No Windows, envie um novo backup ao OneDrive.
2. No celular, abra Simple Backlog e toque em Conectar ao OneDrive, autorize o código no site Microsoft e volte ao app.
3. Confirme biblioteca, capas, categorias, plataformas, detalhes e estatísticas.
4. Feche e reabra sem internet: a cópia local deve continuar disponível.
5. Envie novo backup do PC, volte à rede e toque em Atualizar biblioteca.
6. Importe um arquivo inválido: deve ser rejeitado e a cópia local deve ser preservada.
7. Desconecte no celular: a biblioteca local deve ser mantida e nenhum backup remoto deve ser alterado.

Não inclua backups pessoais, tokens, chaves de assinatura ou APKs de debug no Git.

## Validação de sincronização (0.1.1-preview)

1. Feche a versão anterior do Windows e abra a compilação 0.2.1-preview com sincronização. Ative **Sincronização com Android** nas configurações do OneDrive. Aguarde a publicação inicial.
2. Atualize o Android sem desinstalar a versão anterior. Abra a biblioteca; aguarde a sincronização automática (ou use Atualizar biblioteca).
3. Edite nota/favorito/plataformas no celular e aguarde aproximadamente dois ciclos de 15 s com os aplicativos abertos.
4. Modifique outro jogo no PC: o celular deve receber a mudança sem novo backup manual.
5. Sem conexão, edite um jogo no celular e reabra o aplicativo. A edição deve continuar pendente. Reconecte e aguarde.
6. Edite o mesmo campo no PC e celular enquanto o celular estiver offline. O resultado deve ser um conflito revisável, não perda silenciosa.
7. Teste campos diferentes do mesmo jogo; as mudanças devem ser mescladas.
8. A sincronização usa uma fotografia atualizável da biblioteca (sem credenciais) e arquivos pequenos de edição por operação. A base PC aplica a edição e registra o resultado transacionalmente no SQLite; a confirmação retorna na fotografia. Nenhum arquivo de backup manual é substituído. Arquivos de operações são mantidos nesta prévia para permitir auditoria e reenvio idempotente; compactação/limpeza ainda não implementadas.
9. Não use dois PCs como autoridade da mesma biblioteca. Não restaure a biblioteca nem troque a conta enquanto existirem edições pendentes. A sincronização acontece enquanto os aplicativos estão abertos; não há serviço em segundo plano no Android.
- 0.1.9-preview: indicação discreta de ausência de conexão, sem expor erros de host; detecção de reconexão e retentativa automática.
