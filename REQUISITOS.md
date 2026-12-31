# Simple Backlog — Requisitos v1

Documento consolidado das decisões de 30/12/2026. Substitui as propostas conflitantes do briefing inicial. O protótipo visual não é a implementação final.

## Objetivo
Aplicativo desktop Windows para catalogar jogos de todas as gerações e registrar histórico pessoal, especialmente conclusões. Não é launcher, não detecta, instala ou executa jogos. Não exige conta do Simple Backlog, nem sincroniza biblioteca pessoal em nuvem. Distribuição pública e portátil, se tecnicamente viável.

## Biblioteca
- Uma única grade de capas verticais de tamanho padronizado. Ordem fixa pela data de cadastro, mais recente primeiro. Pesquisa local e filtros por plataforma, gênero, status e avaliação. Menu: Biblioteca, Finalizados, Jogando, Próximos a jogar, Adquiridos, Abandonados, Favoritos, Estatísticas, Configurações e Lixeira.
- Cadastro exclusivamente por pesquisa dinâmica nos bancos online; não há cadastro manual. Os resultados mostram capa, nome, ano, plataformas e tipo de edição. O usuário escolhe pelo menos uma classificação ao adicionar. Evitar duplicados pelo identificador da fonte. Metadados não são editáveis pelo usuário. Atualização manual preserva todos os dados pessoais.
- Status: Finalizados, Jogando, Próximos a jogar, Adquiridos, Abandonados. Podem coexistir quando fizer sentido; o histórico de conclusão é independente e nunca deve ser perdido por uma mudança de status. Não há campo separado de propriedade. Não há wishlist. Favorito e 100% são independentes; diamante discreto para 100% na capa.
- Sorteio respeita os filtros da seção Próximos a jogar. Exclusão pede confirmação; jogos removidos ficam na lixeira com notas, histórico e capa até exclusão permanente, com opção de restauração.

## Registro e detalhes
- Nota pessoal opcional de 0 a 10 (decimais permitidos); anotações livres com salvamento automático; tempo jogado manual; plataforma(s) em que jogou; histórico de conclusões com botão Zerei de novo, data e hora atuais por padrão, editáveis (permitir data aproximada); 100% sem novo status. Preservar registros de conclusões anteriores. Remakes, remasterizações e edições distintas da fonte são registros separados.
- Página com metadados disponíveis na fonte: título, capa, sinopse, lançamento, gênero, plataformas, desenvolvedora, publicadora, franquia, modos, idiomas, classificação, imagens, vídeos e notas externas, quando disponíveis e úteis. Ocultar campos não preenchidos. DLCs/expansões vinculadas ao jogo principal com progresso individual. Não criar listas personalizadas.

## Estatísticas
Jogos cadastrados, finalizados distintos, total de conclusões, 100%, finalizados no ano, nota média, conclusões por ano/plataforma/gênero, período selecionável e outras métricas deriváveis sem preenchimento obrigatório. Datas aproximadas não devem ser fabricadas.

## Dados e integração
- Dados, capas e imagens acessíveis offline. SQLite candidato à persistência e imagens em diretório local. Exportação e restauração de backups completos do próprio Simple Backlog; não importar CSV, JSON ou dados de outros serviços. Backup automático diário quando houver alteração, antes de atualização (a validar), retenção configurável, exportação manual, destino selecionável. Credenciais não entram no backup.
- Preferência: credenciais individuais (BYOK), sem servidor central. IGDB é candidata principal; validar termos de autenticação para desktop distribuído, cobertura, cache e uso de imagens antes de integrar. RAWG pode ser avaliada se necessário; SteamGridDB possível complemento futuro, não requisito. Não incluir segredo no executável. Guardar credenciais com proteção adequada; respeitar limites de API; pesquisa a partir de 3 caracteres com debounce inicial de 350 ms, descarte de respostas obsoletas. Sem login próprio, sem envio de dados pessoais aos provedores. Tradução automática de metadados não foi aprovada.
- Interface PT-BR e inglês desde v1. Outras línguas futuramente. Rótulos estáticos traduzidos; metadados mantidos conforme fonte.

## Design
Tema escuro primeiro, preparado para tema claro depois. Marca própria, logotipo e tipografia originais. Somente referência cromática da Cubo Mágiko: azul-marinho #232D57, azul #2D62AC, coral #EB5B2D, amarelo #FCC01A, turquesa #1D989A, branco-creme #F7F7F2. Neutros adicionais para contraste. Cores não são único indicador de estado.

## Etapas
1. Protótipo visual navegável com dados e artes fictícios; aprovar layout e fluxos, sem integração real nem persistência definitiva.
2. Validar arquitetura Windows (Tauri + React + TypeScript + SQLite é candidata; não definitiva), distribuição e API.
3. Implementar persistência, operações locais, detalhes e histórico; testar.
4. Integrar pesquisa online e cache, respeitando condições e limites.
5. Implementar backup/restauração, testar offline/migração, estatísticas e distribuição.

## Fora do escopo v1
Launcher; conta e sincronização; wishlist; cadastro manual; edição de metadados; importação de terceiros; integrações de conquistas; coleções personalizadas; vistas alternativas e ajuste de tamanho de capas.

## Registro de implementação — etapa 2

Protótipo visual aprovado. Implementação intermediária com Node.js 24 (SQLite nativo) e janela Edge em modo aplicativo. Camada de serviço somente loopback, sem hospedagem remota, com token aleatório e controles de origem. Banco normalizado, transações, revisões de edição, fila de gravação local, validação de classificações e dados, lixeira e restauração. O protótipo HTML original fica separado da interface que usa SQLite. Dados fictícios persistentes em banco de teste separado no LocalAppData, fora da pasta OneDrive; banco real vazio reservado para integração. O shell desktop definitivo e empacotamento portátil seguem pendentes. Pesquisa online, cache de imagens reais e backups não implementados nesta etapa.

## Validação do usuário - etapa de persistência

Abertura no Windows e preservação dos dados após fechar e reabrir confirmadas pelo usuário. Filtro de gerações removido por não ser útil; mantidos plataforma, gênero, status e avaliação.

## Registro de implementação — integração online

IGDB integrada por meio da camada de serviço local e credenciais individuais do usuário (Client ID e Client Secret protegidos com DPAPI; token de acesso em memória). Pesquisa dinâmica com debounce, descarte de respostas antigas, limite de consultas e cache curto. Cadastro com classificação obrigatória e verificação de duplicidade pelo ID IGDB, persistência de metadados e capas no LocalAppData, atualização preservando avaliação, notas, status, histórico e progresso de expansões. Resultados distinguem edições e omitem DLCs dependentes da lista principal. Sem cadastro manual. Biblioteca real vazia separada da demonstração persistente; o atalho principal abre a real. A autenticação real precisa ser testada pelo usuário e o modelo de distribuição pública validado quanto aos termos do provedor. Backup, outras mídias (capturas e trailers) e empacotamento final ainda pendentes.

## Validação e implementação — backups

Usuário confirmou funcionamento da conexão IGDB real, pesquisa, cadastro e persistência. Consulta offline ainda não testada pelo usuário. Backup automático diário após alterações com retenção configurável (10 por padrão) e pasta escolhida na interface; execução enquanto o app estiver aberto ou na próxima abertura, sem serviço em segundo plano. Exportação e restauração do próprio Simple Backlog em arquivo único `.slbbackup`, com cópia consistente do SQLite, capas referenciadas, preferências e integridade por SHA-256. Credenciais excluídas. Restauração exige confirmação, valida dados e cria backup de segurança anterior à substituição; ambientes de teste e real não se misturam. Backup não criptografado e diretório de backup específico de cada instalação mantido localmente. Distribuição final e verificação offline no computador do usuário seguem pendentes.

## Distribuição de teste

Pacote Windows x64 0.1.0-preview: lançador .exe, Node.js oficial incluído, interface Edge em modo aplicativo. Sem instalação do Node.js e sem dados pessoais no pacote. Dados continuam no perfil local do Windows; mudança de PC por exportação/restauração. Autoteste do pacote e 15 testes do backend aprovados; abertura interativa e comportamento offline no computador do usuário ainda a validar. Publicação, termos da API, atualização do runtime e assinatura digital pendentes.
Versão 0.1.1-preview: correção da abertura quando o processo inicial do Edge encerra antes da interface. 19 testes automatizados aprovados; validação interativa pendente.

Versão 0.1.2-preview: janela própria WebView2, sem perfil de navegador Edge. Backend e dados inalterados; fechamento aguarda operações pendentes. Testes automatizados de backend e detecção do WebView2 aprovados; abertura interativa pendente.

Versão 0.1.3-preview: paleta visual da Cubo Mágiko aplicada aos elementos funcionais, mantendo tema escuro, layout e dados. 19 testes backend, 44 verificações de interface e inspeção visual em 1440x960 concluídos. Tema claro permanece pendente.
