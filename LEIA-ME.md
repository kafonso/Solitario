# Solitário (Klondike) para Android

## Como gerar o APK no GitHub
1. Cria uma conta em github.com (se ainda não tiveres).
2. Carrega em "New repository", dá-lhe o nome `Solitario` e cria-o.
3. Na página do repositório, escolhe "uploading an existing file".
4. Descompacta o zip no computador e arrasta para lá **todo o conteúdo** da pasta `Solitario`
   (incluindo a pasta `.github`). Carrega em "Commit changes".
   - Se a pasta `.github` não aparecer (é uma pasta escondida), cria o ficheiro à mão:
     "Add file" > "Create new file", nome `.github/workflows/build.yml`, e cola lá o conteúdo.
5. Vai ao separador "Actions". A compilação começa sozinha e demora uns 3 a 5 minutos.
6. Quando ficar verde, abre a compilação e, em "Artifacts", descarrega `Solitario-APK`.
   Vem num zip: lá dentro está o `app-debug.apk`.
7. Passa o APK para o telemóvel e abre-o. O Android vai pedir para permitir
   "instalar apps desconhecidas" — aceita só para esta instalação.

## Como se joga
- Toca no monte (canto superior esquerdo) para virar uma carta.
- Toca numa carta para ela ir sozinha para o melhor sítio, ou arrasta-a com o dedo.
- "Desfazer" volta atrás uma jogada.
- Quando todas as cartas estiverem à vista, o jogo acaba sozinho.
