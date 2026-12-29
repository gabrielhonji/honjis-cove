# HONJI Cove: first steps / primeiros passos

## English

HONJI Cove is a modified version of Cove for organizing and watching movies and series. The library is local and account sync is not configured in this build. The app includes no movies or playback links.

### 1. Download and open

1. Download the Windows ZIP from the [v1.0 release](https://github.com/gabrielhonji/honjis-cove/releases/tag/v1.0) and save it to Downloads.
2. Right-click the ZIP, select **Extract all**, choose a folder such as Documents, and extract it. Open the extracted `HONJI-Cove-Windows` folder.
3. Double-click **Cove.exe**. Do not run it from inside the ZIP.
4. Windows may warn that the app is unrecognized because it is unsigned. Verify the sender and file. If you trust them and the warning offers the option, choose **More info** and then **Run anyway**. Do not turn off Windows protection. If the computer blocks the app without offering that option, ask the person responsible for the computer for help.

### 2. Obtain your TMDB key

TMDB supplies names, posters, and information about movies and series. A personal-use key is free under TMDB's terms; each person must obtain their own.

1. In the setup window, select **English** and click **Open TMDB to request your key**. Alternatively, visit [themoviedb.org](https://www.themoviedb.org/).
2. Create an account or sign in. Confirm your email if requested.
3. Open **API** in account settings and follow TMDB's instructions to request a personal-use key. Read the terms and accept them only if you agree. The site may request additional information.
4. Copy the 32-character **API Key v3**, not the longer **API Read Access Token**.
5. Return to Cove, paste the key, and click **OK**. The field masks it. If rejected, check that you copied the v3 key without spaces; if verification is unavailable, check your connection and retry.

The key stays on your computer. Do not send it to anyone or share the configuration file. [TMDB's help](https://developer.themoviedb.org/docs/faq) explains the request; the website may change.

### 3. Create a profile

Choose **English** or **Português (Brasil)** in the assistant and click **Get started**. Choose a profile name and continue. You can choose genres now or later. The sources screen accepts an address you chose; you can add it later. Finish with **Start watching**. To change language later, open **Interface → Language → Interface language** in profile settings.

The assistant and import screens include Portuguese; other Cove menus may remain in English. The prepared defaults prefer Brazilian Portuguese subtitles and original audio when available. Fresh profiles already contain OpenSubtitles v3, SubtitleVideo, JustWatch, and IntroSkip on first opening. Audio and subtitle preferences can be changed in settings. Subtitles are not guaranteed for every title or version.

### 4. Add a source and watch

Cove needs a compatible provider to find videos; none is included. In the setup assistant, paste the complete address of a provider you chose into the sources field and click **Add**. Later, find **Profile → Addons → Provider addons → Add an addon**. Use only sources you have the right to access. A subtitle provider is separate from a video source.

Search for a title, open its details, select **Watch**, and choose an option. Availability, language, and speed depend on the provider. Use the player controls for audio and subtitles. Playback and automatic subtitle selection in this distribution still need final testing.

For a series, open **Segment timing** (the clock in the player controls) to adjust intro, recap and credits timing for the series or a season. Use `-2:49` to start 2 minutes and 49 seconds earlier, for example. These adjustments apply to external timestamps; labelled chapters in the video take precedence. Settings are local to the active profile. Offline downloads are not yet available.

Right-click a poster and select **More like this** to influence recommendations without changing your rating. After changing rating boundaries in **Settings → Content**, return to Home and select **Show updates**, or restart the app.

### 5. Import from Letterboxd

1. Sign in on Letterboxd and open [Export your data](https://letterboxd.com/user/exportdata/). Generate and download the export ZIP.
2. In Cove, select the profile that should receive the films. Open **Profile → Settings → Content** and find **Letterboxd**.
3. Select **Choose ZIP or CSV** and choose the downloaded ZIP. For a separate CSV, choose `ratings.csv`, `watched.csv`, or `watchlist.csv`.
4. Check watched, rating, and watchlist counts and the records requiring review. Select **Confirm import** only if you agree.
5. Check the result and **My List**. Use **Review import records** for ambiguous or conflicting entries. Reviews and favorites may not import; keep the original Letterboxd ZIP.

To identify films, the importer sends title and year to TMDB. Your history and the original file stay on your computer.

### If something goes wrong

- **Cove closes without opening:** extract the whole folder and try `INICIAR-HONJI.cmd`. For a Windows warning, see step 1.
- **Key rejected:** check that it is the 32-character v3 key and the TMDB request is complete. Retry later if the site or network is unavailable.
- **Empty catalog:** check your connection and key; the first request may take a moment.
- **No source:** check that a video provider is installed and enabled. Some addons offer only subtitles or catalogs.
- **Missing subtitle:** check whether a subtitle provider is enabled and whether it has a subtitle for that video version. Choose one in the player controls.
- **Import does not start:** select the Letterboxd ZIP or one of the listed CSV files and retry. Do not delete your export.
- **Windows network prompt:** read it and choose based on your trust and needs. Changing the firewall is not necessary to watch a local file.

In this portable package, your data lives in `dados-portateis` inside the extracted folder. Keep `honji-portable.mode`, and do not share the data folder: it contains your library and key. Keep private backups. This version was partially tested on 64-bit Windows 11; Windows 10 has not been validated.

---

## Português (Brasil)

O HONJI Cove é uma versão modificada do Cove para organizar e assistir a filmes e séries. Você usará uma biblioteca local; a sincronização de conta não está configurada nesta versão. O aplicativo não traz filmes nem links de reprodução.

### 1. Baixar e abrir

1. Baixe o arquivo `HONJI-Cove-Windows-1.0-candidato.zip` na [release v1.0](https://github.com/gabrielhonji/honjis-cove/releases/tag/v1.0) e salve-o em Downloads.
2. Clique com o botão direito no ZIP, escolha **Extrair tudo**, escolha uma pasta como Documentos e clique em **Extrair**. Abra a pasta extraída `HONJI-Cove-Windows`.
3. Dê dois cliques em **Cove.exe**. Não rode o aplicativo de dentro do ZIP.
4. O Windows pode avisar que o aplicativo não é reconhecido porque esta versão não tem assinatura digital. Confira com quem enviou se o arquivo é o esperado. Se confiar nele e o aviso oferecer essa opção, clique em **Mais informações** e depois em **Executar assim mesmo**. Não desligue a proteção do Windows. Se o computador bloquear a abertura sem oferecer essa opção, peça ajuda ao responsável pela máquina.

### 2. Criar sua chave TMDB

O TMDB fornece os nomes, cartazes e informações de filmes e séries. A chave é gratuita para uso pessoal, conforme as condições do TMDB, mas cada pessoa deve obter a sua.

1. A janela começa em inglês. Para português, selecione **Português (Brasil)** e clique em **Abrir o site do TMDB para criar sua chave**. Caso prefira, acesse [themoviedb.org](https://www.themoviedb.org/) no navegador.
2. Crie sua conta ou entre na conta que já possui. Confirme seu e-mail se o site solicitar.
3. Nas configurações da conta, abra **API** e siga as instruções do TMDB para solicitar uma chave de uso pessoal. Leia e aceite as condições do próprio TMDB se concordar. Algumas informações podem ser solicitadas pelo site.
4. Copie a **API Key v3**, uma sequência de 32 letras e números. Não copie o token longo chamado **API Read Access Token**.
5. Volte ao Cove, cole a chave na caixa e clique em **OK**. Ela aparece escondida por pontos. Se disser que é inválida, copie a chave v3 novamente, sem espaços. Se não conseguir verificar, confira a internet e tente novamente.

A chave fica no seu computador. Não a envie para outras pessoas nem compartilhe o arquivo de configuração. A [ajuda do TMDB](https://developer.themoviedb.org/docs/faq) explica a solicitação; a aparência do site pode mudar.

### 3. Criar o perfil

Escolha **English** ou **Português (Brasil)** no assistente e clique em **Get started / Começar**. Escolha o nome do perfil e avance. Você pode escolher gêneros ou deixar para depois. A tela de fontes aceita um endereço que você tenha escolhido; também é possível adicioná-lo mais tarde. Ao terminar, clique em **Start watching / Começar a assistir**. Para alterar o idioma depois, procure **Interface → Language → Interface language** nas configurações do perfil.

O assistente e a importação oferecem português; outros menus do Cove ainda podem aparecer em inglês.

O padrão preparado é legenda em português do Brasil e áudio original, quando existirem. Em um perfil novo, OpenSubtitles v3 e SubtitleVideo já estão instalados na primeira abertura, junto de JustWatch e IntroSkip. As preferências de áudio e legenda podem ser alteradas nas configurações. Uma legenda não é garantida para todo título ou versão.

### 4. Adicionar uma fonte e assistir

O Cove precisa de um fornecedor compatível para encontrar vídeos; ele não inclui um. Na configuração inicial, cole o endereço completo do fornecedor no campo de fontes e clique em **Add**. Mais tarde, procure **Profile → Addons → Provider addons → Add an addon**. Escolha somente fontes que você tenha direito de usar. Um fornecedor de legendas é separado de uma fonte de vídeo.

Pesquise um título pela lupa, abra os detalhes, clique em **Watch** e escolha uma opção. A disponibilidade, o idioma e a velocidade dependem do fornecedor. Para áudio e legendas, use os controles do player. A reprodução e a escolha automática de legenda desta distribuição ainda precisam de teste final.

Em uma série, abra **Segment timing** (o relógio nos controles do player) para ajustar abertura, recap e créditos por série ou temporada. Por exemplo, `-2:49` antecipa o momento em 2 minutos e 49 segundos. O ajuste vale para marcações externas; capítulos identificados no vídeo têm prioridade. As configurações são locais ao perfil ativo. Downloads offline ainda não estão disponíveis.

Clique com o botão direito em um pôster e selecione **More like this** para influenciar recomendações sem alterar sua nota. Depois de mudar os limites em **Settings → Content**, volte à Home e selecione **Show updates**, ou reinicie o aplicativo.

### 5. Importar do Letterboxd

1. No site do Letterboxd, entre na sua conta e abra [Export your data](https://letterboxd.com/user/exportdata/). Gere e baixe a exportação ZIP.
2. No Cove, escolha o perfil que receberá os filmes. Abra **Profile → Settings → Content** e encontre **Letterboxd**.
3. Clique em **Choose ZIP or CSV / Selecionar ZIP ou CSV** e escolha o ZIP baixado. Para importar um CSV separado, escolha o arquivo `ratings.csv`, `watched.csv` ou `watchlist.csv`.
4. Confira as contagens de assistidos, avaliações e watchlist, além dos títulos que precisam de revisão. Clique em **Confirm import / Confirmar importação** somente se estiver de acordo.
5. Confira o resultado e **My List**. Use **Review import records / Revisar pendências** para registros ambíguos ou conflitantes. Reviews e favoritos podem não ser importados; mantenha o ZIP original do Letterboxd.

Para identificar filmes, o importador consulta o TMDB com título e ano. O histórico e o arquivo de origem permanecem no computador.

### Se algo não funcionar

- **O Cove fecha sem abrir:** confira se extraiu toda a pasta e tente `INICIAR-HONJI.cmd`. Se um aviso do Windows impedir a abertura, leia o item 1.
- **Chave rejeitada:** confira se é a chave v3 de 32 caracteres e se a conta TMDB terminou a solicitação. Se o site ou a rede estiverem indisponíveis, tente mais tarde.
- **Catálogo vazio:** confira a conexão e a chave. A primeira consulta pode demorar um pouco.
- **Nenhuma fonte:** verifique se adicionou e ativou um fornecedor de vídeo; alguns só oferecem legendas ou catálogos.
- **Legenda ausente:** confira se um fornecedor de legendas está ativo e se existe opção compatível com a versão do vídeo. Você pode escolhê-la nos controles do player.
- **Importação não começa:** confira se selecionou o ZIP do Letterboxd ou um dos CSVs indicados e tente novamente. Não apague sua exportação.
- **Pedido de rede do Windows:** leia o aviso e escolha conforme sua confiança e necessidade. Não é necessário alterar o Firewall para assistir a um arquivo local.

Neste pacote portátil, seus dados ficam em `dados-portateis`, dentro da pasta extraída. Não remova o arquivo `honji-portable.mode` e não compartilhe essa pasta de dados: ela contém sua biblioteca e chave. Guarde cópias privadas dos seus dados. Esta versão foi ensaiada parcialmente no Windows 11 de 64 bits; Windows 10 não foi homologado.
