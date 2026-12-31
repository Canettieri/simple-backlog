# Simple Backlog — copyright, license and branding

Copyright (c) 2026 Paulo Canettieri, to the extent of his rights in the project.

## Software

The original Simple Backlog software is distributed under the GNU General Public License, version 3 only (GPL-3.0-only), with the narrowly scoped WebView2 linking exception below. The complete GPL text is in [LICENSE](LICENSE). The software is provided without warranty as described in that license. Contributions and third-party material retain their applicable copyright notices and terms.

### WebView2 linking exception (additional permission under GPLv3 section 7)

To the extent of his copyright rights in Simple Backlog, Paulo Canettieri grants permission to link or combine the GPL-covered Simple Backlog code with the official Microsoft WebView2 SDK libraries and to convey the resulting executable together with those libraries, subject to their own applicable license terms. This permission also covers using the resulting program with the separately installed Microsoft WebView2 Runtime. The corresponding source of Simple Backlog and of all other GPL-covered material must still be provided in accordance with the GPLv3; this additional permission does not require providing the source code of the unmodified official WebView2 SDK libraries or Runtime solely because they are linked or combined with Simple Backlog. No permission to redistribute Microsoft components beyond their own license terms is granted. All other GPLv3 conditions remain in effect. This exception does not extend to unrelated libraries or other non-GPL components. Recipients may remove this additional permission as provided in GPLv3 section 7.

**Resumo em português:** o código original permanece sob GPL v3. Esta permissão adicional abrange exclusivamente a vinculação e distribuição com as bibliotecas oficiais do SDK WebView2 da Microsoft, respeitando a licença própria desses componentes, e o uso do Runtime instalado separadamente. A disponibilização do código-fonte correspondente do Simple Backlog continua obrigatória nos termos da GPL.

Source code and development documentation are available at https://github.com/Canettieri/simple-backlog. The source archives linked from each release identify the source used for that release; future portable builds include an explicit source reference.

## Project identity / Identidade do projeto

The Simple Backlog name and smiling controller logo identify the original project. This license grants no trademark or endorsement rights in the project identity. No registered-trademark status is asserted.

The original logo assets are separately reserved: `app/assets/app-icon.png`, `packaging/app-icon.png` and `packaging/SimpleBacklog.ico`. Permission is granted to reproduce them when distributing the unmodified official project (including its source), and for personal builds, testing and documentation of the original project. The original artwork and identity are not otherwise licensed for branding modified projects. Modified versions may freely identify their origin accurately, but should use their own name and logo and must not imply endorsement by the original project. They may replace the icon files and generate their own artwork. This branding policy does not restrict the use, modification or redistribution of the GPL-covered code itself.

O nome e o logotipo identificam o projeto original. Versões modificadas podem informar sua origem, mas devem usar identidade própria e não sugerir endosso oficial. O código pode ser usado, modificado e distribuído conforme a GPL v3, sem restrições adicionais sobre o próprio código.

## Third-party components / Componentes de terceiros

- Lucide interface icons: ISC license and MIT license for Feather-derived icons (including trash); source: https://github.com/lucide-icons/lucide. The full upstream license is reproduced below.
- Node.js (including its bundled third-party components): copyright and license notices in `packaging/licenses/NODE-LICENSE.txt` in the source repository, and `licenses/NODE-LICENSE.txt` in the portable package. Source: https://github.com/nodejs/node/tree/v24.15.0.
- Microsoft WebView2 SDK 1.0.2903.40: distributed under its own license and notices, supplied verbatim by the official NuGet package and included in the portable package as `licenses/WEBVIEW2-LICENSE.txt` and `licenses/WEBVIEW2-NOTICE.txt`. Package: https://www.nuget.org/packages/Microsoft.Web.WebView2/1.0.2903.40.
- Microsoft WebView2 Runtime and Windows/.NET Framework are separately installed system components subject to their respective terms; they are not included in the Simple Backlog distribution.
- IGDB game metadata and real game covers are supplied by IGDB and their respective rights holders. They are not licensed under the Simple Backlog GPL and are not bundled in the released package. Use is subject to the provider's terms.
- Linux packages use Electron (MIT and its third-party components under their own terms), with the original Electron and Chromium notices and corresponding upstream source references retained in the distribution. The AppImage format uses the upstream type2 runtime, with its license and source reference included. The WebView2 exception is specific to Windows WebView2 and does not extend to Electron.

The GPL does not replace any third-party license or give rights in third-party assets. The SDK's separate redistribution notice is retained; the WebView2 linking exception above applies only within its stated scope.

### Lucide / Feather — upstream license

ISC License

Copyright (c) 2026 Lucide Icons and Contributors

Permission to use, copy, modify, and/or distribute this software for any
purpose with or without fee is hereby granted, provided that the above
copyright notice and this permission notice appear in all copies.

THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.

---

The following Lucide icons are derived from the Feather project:

airplay, alert-circle, alert-octagon, alert-triangle, aperture, arrow-down-circle, arrow-down-left, arrow-down-right, arrow-down, arrow-left-circle, arrow-left, arrow-right-circle, arrow-right, arrow-up-circle, arrow-up-left, arrow-up-right, arrow-up, at-sign, calendar, cast, check, chevron-down, chevron-left, chevron-right, chevron-up, chevrons-down, chevrons-left, chevrons-right, chevrons-up, circle, clipboard, clock, code, columns, command, compass, corner-down-left, corner-down-right, corner-left-down, corner-left-up, corner-right-down, corner-right-up, corner-up-left, corner-up-right, crosshair, database, divide-circle, divide-square, dollar-sign, download, external-link, feather, frown, hash, headphones, help-circle, info, italic, key, layout, life-buoy, link-2, link, loader, lock, log-in, log-out, maximize, meh, minimize, minimize-2, minus-circle, minus-square, minus, monitor, moon, more-horizontal, more-vertical, move, music, navigation-2, navigation, octagon, pause-circle, percent, plus-circle, plus-square, plus, power, radio, rss, search, server, share, shopping-bag, sidebar, smartphone, smile, square, table-2, tablet, target, terminal, trash-2, trash, triangle, tv, type, upload, x-circle, x-octagon, x-square, x, zoom-in, zoom-out

The MIT License (MIT) (for the icons listed above)

Copyright (c) 2013-present Cole Bemis

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
