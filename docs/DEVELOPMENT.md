# Desenvolvimento do Simple Backlog

## Estrutura

| Pasta ou arquivo | Finalidade |
| --- | --- |
| `app/` | Interface HTML, CSS e JavaScript |
| `backend/` | Serviço local, SQLite, IGDB, credenciais e backups |
| `packaging/` | Launcher Windows Forms, recursos e script de compilação |
| `scripts/` | Atalhos auxiliares de desenvolvimento e teste |
| `tests/` | Testes automatizados e interfaces de teste |
| `prototype/` | Protótipo visual inicial |
| `.github/workflows/release.yml` | Compilação e publicação automatizadas |
| `VERSION` | Versão padrão para a compilação local |

## Pré-requisitos e compilação local

O pacote portátil destina-se ao Windows x64. Para compilá-lo localmente:

- Windows com .NET Framework e PowerShell.
- [Node.js v24.15.0 x64](https://nodejs.org/dist/v24.15.0/win-x64/node.exe), com o binário oficial esperado pelo script.
- [WebView2 SDK 1.0.2903.40](https://www.nuget.org/packages/Microsoft.Web.WebView2/1.0.2903.40): baixe o arquivo `microsoft.web.webview2.1.0.2903.40.nupkg` para a raiz do projeto.
- Microsoft WebView2 Runtime para o autoteste do executável.

A partir da raiz:

```powershell
./packaging/build.ps1
```

Se o Node.js não estiver no caminho padrão, use `-NodePath` para informar o executável. É possível selecionar a versão explicitamente com `-Version`, indicar o SDK com `-SdkPackage` e escolher outra saída com `-OutputDirectory`.

O script valida os checksums do Node.js, sua licença e o SDK, compila o launcher, executa um autoteste e cria o ZIP e o SHA-256 em `dist/`. Compilações anteriores não são sobrescritas. Os dados pessoais nunca são incluídos no pacote.

## Testes

O launcher Linux está em `packaging/linux/`; o script `bash packaging/linux/build.sh` gera AppImage e TAR.GZ em um host Linux x86_64 com curl, jq, unzip, tar, Xvfb e bibliotecas de desktop instalados. As versões fixadas das dependências são baixadas de releases oficiais e conferidas pelos digests publicados no GitHub. Não é necessário instalar pacotes npm. O workflow `Build Linux x64` executa os testes e gera artefatos de teste sem publicar uma release. O workflow de release reúne os artefatos Linux com o ZIP Windows.


Execute os testes do backend em Windows:

```powershell
$tests = @(Get-ChildItem -LiteralPath tests -Filter '*.test.cjs' | ForEach-Object FullName)
node --test @tests
```

As páginas `tests/ui.html`, `tests/online-ui.html` e `tests/backup-ui.html` verificam os fluxos da interface com serviços simulados. As credenciais utilizadas nesses testes são fictícias; não é necessário conectar a API real para executá-los.

## Publicação de versões

O GitHub Actions utiliza a versão da tag. O envio de uma nova tag de versão aciona o workflow, que baixa e valida as dependências, executa os testes, compila, verifica o pacote e publica o ZIP e o checksum.

Exemplos de tags válidas: `v0.1.7-preview`, `v0.2.0-beta.1`, `v1.0.0`.

```powershell
git tag v0.1.7-preview
git push origin v0.1.7-preview
```

Tags com sufixo `alpha`, `beta`, `rc` ou `preview` são publicadas como pré-releases. Mantenha o changelog e a versão local atualizados a cada lançamento. O workflow também admite execução manual em **Actions → Release Windows and Linux x64 → Run workflow**, na branch `main`, informando uma nova tag.

## Armazenamento e privacidade

O serviço HTTP permanece no loopback, protegido por token de sessão e controles de origem. A biblioteca real e a demonstração ficam separadas no perfil local do Windows. A credencial individual da IGDB é protegida com Windows DPAPI; o token de API permanece em memória.

Não envie bancos de dados, capas reais em cache, credenciais, backups, logs ou pacotes compilados ao repositório. Dados de teste fictícios são mantidos separadamente.

O arquivo `.slbbackup` utiliza verificações de integridade SHA-256. A biblioteca e as capas não são criptografadas; as credenciais IGDB, quando incluídas opcionalmente, são protegidas por senha e criptografia. A restauração valida o conteúdo e cria uma cópia de segurança antes da substituição da biblioteca.
## Licença e distribuição

O código original é licenciado sob GPL-3.0-only, com uma permissão adicional específica para o WebView2, nos termos da seção 7 da GPL v3. Consulte `LICENSE` e `NOTICE.md` (incluindo a exceção, os termos da identidade visual e os avisos de dependências).

O script de compilação inclui esses documentos no pacote e os registra no manifesto de integridade. Nas compilações do GitHub Actions, `-SourceCommit` informa o commit exato usado para a release; o leia-me do ZIP e as notas da release apontam para o arquivo de código-fonte correspondente. O GitHub também gera seus próprios arquivos de código-fonte por tag.

As licenças originais do Node.js e do WebView2 SDK continuam separadas. Não inclua credenciais nem capas reais de jogos na distribuição.
