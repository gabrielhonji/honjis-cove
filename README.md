# HONJI's Cove

## English

HONJI's Cove is an independent personal adaptation of [Cove](https://github.com/coveninja/cove), an open-source media application. It is based on Cove v1.6.0, upstream commit `1db340a93cdad0e61822fd892f7d178132a54da1`. The prepared Windows candidate corresponds to HONJI's Cove code revision `f107bc8`. Credit for the original application belongs to the Cove project and its contributors.

This version adds or adapts Letterboxd import and review, half-star ratings, profile-aware recommendations, subtitle and audio menus, catalog controls, Windows fullscreen behavior, and player stability. It does not host media or include a video source. Availability and access depend on the provider you choose and your rights to its content.

Under **Settings → Content**, rating boundaries can be adjusted per profile for recommendations. Search can recover some single-letter typos. Credits depend on the timestamps available from external providers; offline downloads are not yet supported.

During a series, **Segment timing** adjusts external intro, recap and credits timestamps for the series or one season. Negative values advance the timing; positive values delay it. Labelled chapters in the video take precedence. Right-click a poster and choose **More like this** to influence recommendations without changing your rating. These preferences remain local to each profile. After changing rating boundaries, return to Home and select **Show updates**, or restart the app.

### Windows: download and first opening

1. Obtain the Windows ZIP from the project owner or a release if one is made available. This local repository does not currently offer a public download.
2. Extract the ZIP, open `HONJI-Cove-Windows`, and run `Cove.exe`. The executable is unsigned, so Windows may display a warning. Verify the sender and file before deciding whether to run it.
3. The initial window starts in English and offers **Português (Brasil)**. Obtain your own TMDB API v3 key through your TMDB account, enter it in the app, and follow the setup assistant. The key stays on your computer.
4. Choose a profile. In the assistant's **Sources** screen, optionally paste the address of a playback source you chose. This project does not supply torrent or streaming source addresses.

English is the initial interface language; Portuguese (Brazil) can be selected in setup or under **Interface → Language**. The assistant and import screens include Portuguese; other menus can remain in English. Audio defaults to original and preferred subtitles to Brazilian Portuguese when available. Both can be changed in settings.

Fresh profiles start with OpenSubtitles v3 and SubtitleVideo as subtitle addons, along with the existing Cove utilities JustWatch and IntroSkip. These addons do not guarantee subtitles for every title or edition. No additional playback source is installed by default.

### Letterboxd

Export your Letterboxd data and open **Profile → Settings → Content → Letterboxd**. Select the export ZIP or `ratings.csv`, `watched.csv`, or `watchlist.csv`. Review the counts and matches before confirming. The app reports imported and existing records, conflicts, and items needing review; it does not automatically overwrite conflicts. It sends title and year to TMDB to identify films. Keep the original export: reviews and favorites are not guaranteed to import. The [first-steps guide](docs/GUIA-PRIMEIROS-PASSOS.md) has detailed instructions.

### Data, support and development

The prepared portable package uses its own `dados-portateis` folder. Keep `honji-portable.mode` in the extracted folder, back up your data privately, and never share the data folder or your key. Sync is not configured in this build. The previous candidate was tested on Windows 11; Windows 10 has not been validated. Automatic subtitle selection still needs manual validation.

For development, use JDK 21 and the Gradle wrapper in `app`; see [README-UPSTREAM.md](README-UPSTREAM.md) for the original build documentation. Legacy packaging scripts assume a prepared local development environment and are not a general installer. The original GitHub workflows are retained as disabled examples in `docs/upstream-workflows`; review and adapt them before enabling CI or releases. This snapshot has no remote or public release configured.

### License and attribution

HONJI's Cove builds on the work of the [Cove project](https://github.com/coveninja/cove) and its contributors and remains licensed under the [GNU AGPL-3.0](LICENSE). Preserve upstream copyrights, notices, and applicable third-party licenses when distributing it. The app does not grant rights to media obtained through other services.

---

## Português (Brasil)

HONJI's Cove é uma adaptação pessoal e independente do [Cove](https://github.com/coveninja/cove), um aplicativo de mídia de código aberto. Ela usa como base o Cove v1.6.0, commit upstream `1db340a93cdad0e61822fd892f7d178132a54da1`. O candidato Windows preparado corresponde à revisão `f107bc8` do código HONJI's Cove. O crédito pelo aplicativo original pertence ao projeto Cove e seus colaboradores.

Esta versão adiciona ou adapta importação e revisão do Letterboxd, avaliações com meias estrelas, recomendações por perfil, menus de legenda e áudio, controles de catálogo, comportamento de tela cheia no Windows e estabilidade do player. Ela não hospeda mídia nem inclui uma fonte de vídeo. A disponibilidade e o acesso dependem do fornecedor escolhido e dos seus direitos sobre o conteúdo.

Em **Settings → Content**, os limites de avaliação usados nas recomendações podem ser ajustados por perfil. A busca recupera alguns erros de uma letra. Os créditos dependem das marcações disponíveis em serviços externos; downloads offline ainda não estão disponíveis.

Durante uma série, **Segment timing** ajusta as marcações externas de abertura, recap e créditos para toda a série ou uma temporada. Valores negativos antecipam o momento; positivos atrasam. Capítulos identificados no vídeo têm prioridade. Clique com o botão direito em um pôster e escolha **More like this** para influenciar as recomendações sem alterar sua nota. Essas preferências são locais e independentes por perfil. Depois de alterar os limites das notas, volte à Home e selecione **Show updates**, ou reinicie o aplicativo.

### Windows: baixar e abrir pela primeira vez

1. Obtenha o ZIP Windows com quem mantém o projeto ou em uma release, caso ela seja disponibilizada. Este repositório local ainda não oferece download público.
2. Extraia o ZIP, abra `HONJI-Cove-Windows` e execute `Cove.exe`. O executável não é assinado e o Windows pode exibir um aviso. Confira o remetente e o arquivo antes de decidir se vai executá-lo.
3. A janela inicial começa em inglês e oferece **Português (Brasil)**. Obtenha sua própria chave TMDB API v3 na sua conta TMDB, informe-a no aplicativo e siga o assistente. A chave fica no seu computador.
4. Escolha um perfil. Na tela **Sources / Fontes** do assistente, você pode colar o endereço de uma fonte de reprodução escolhida por você. Este projeto não fornece endereços de fontes de torrent ou streaming.

O idioma inicial da interface é inglês; português (Brasil) pode ser escolhido no assistente ou em **Interface → Language**. O assistente e a importação incluem português; outros menus podem continuar em inglês. O áudio padrão é o original e as legendas preferidas são em português brasileiro quando disponíveis. Ambos podem ser alterados nas configurações.

Perfis novos já começam com os addons de legenda OpenSubtitles v3 e SubtitleVideo, além das utilidades JustWatch e IntroSkip, existentes no Cove. Esses addons não garantem legenda para todo título ou edição. Nenhuma fonte adicional de reprodução é instalada por padrão.

### Letterboxd

Exporte seus dados do Letterboxd e abra **Profile → Settings → Content → Letterboxd**. Selecione o ZIP exportado ou `ratings.csv`, `watched.csv` ou `watchlist.csv`. Confira contagens e correspondências antes de confirmar. O aplicativo informa registros importados e existentes, conflitos e itens para revisão; conflitos não são sobrescritos automaticamente. Ele envia título e ano ao TMDB para identificar filmes. Guarde a exportação original: reviews e favoritos não têm importação garantida. O [guia de primeiros passos](docs/GUIA-PRIMEIROS-PASSOS.md) traz o passo a passo.

### Dados, suporte e desenvolvimento

O pacote portátil preparado usa sua própria pasta `dados-portateis`. Mantenha `honji-portable.mode` na pasta extraída, faça backups privados e não compartilhe a pasta de dados nem sua chave. A sincronização não está configurada nesta versão. O candidato anterior foi testado no Windows 11; Windows 10 não foi homologado. A seleção automática de legendas ainda precisa de validação manual.

Para desenvolvimento, use JDK 21 e o Gradle wrapper em `app`; consulte [README-UPSTREAM.md](README-UPSTREAM.md) para a documentação de build original. Os scripts antigos de empacotamento pressupõem um ambiente local preparado e não são um instalador geral. Os workflows originais do GitHub foram mantidos como exemplos desativados em `docs/upstream-workflows`; revise-os e adapte-os antes de habilitar CI ou releases. Este snapshot não configura remoto nem release pública.

### Licença e atribuição

HONJI's Cove é baseado no trabalho do [projeto Cove](https://github.com/coveninja/cove) e de seus colaboradores e continua licenciado sob a [GNU AGPL-3.0](LICENSE). Preserve direitos autorais, avisos e licenças de terceiros aplicáveis ao distribuí-lo. O aplicativo não concede direitos sobre mídia obtida por outros serviços.
