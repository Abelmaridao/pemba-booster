# Pemba Booster

App Android nativo (Kotlin) que otimiza o telemóvel antes/durante o jogo: fecha apps em
segundo plano, ativa o modo "Não incomodar" e mostra o Free Fire / Free Fire MAX detetados no
telemóvel (com o ícone real deles), prontos a abrir com um toque.

Pensado especialmente para telemóveis fracos (testado a pensar no itel P38 — Android 11 Go, 2GB
de RAM): sem Jetpack Compose, sem serviços em segundo plano, sem overlay de FPS (que gastaria
RAM que precisamos de poupar).

## Como publicar no GitHub

1. Cria um repositório novo (por exemplo `pemba-booster`).
2. Envia TODOS estes ficheiros e pastas, mantendo a estrutura exata:
   - `app/` (com tudo lá dentro)
   - `.github/workflows/android.yml`
   - `build.gradle`, `settings.gradle`, `gradle.properties`
3. Vai a **Actions** no repositório — o workflow "Compilar Pemba Booster" deve aparecer e
   começar sozinho (ou corre-o manualmente com "Run workflow").
4. Quando terminar (ícone verde ✅), abre essa execução → em baixo, em **Artifacts**, descarrega
   `pemba-booster-debug` — lá dentro está o `.apk`.
5. Passa o APK para o telemóvel e instala (pode pedir para ativares "Instalar de fontes
   desconhecidas").

## Permissões pedidas ao utilizador

- **Modo não incomodar**: pedido através de um ecrã do próprio Android (Definições), não é
  automático — o utilizador tem de tocar em "Ativar" dentro da app.

## Próximos passos possíveis

- Lista de mais jogos suportados (não só Free Fire).
- Overlay opcional de FPS/temperatura durante o jogo (consome mais RAM — melhor para telemóveis
  com 3GB+).
- Atalho no ecrã principal do telemóvel para otimizar com um toque, sem abrir a app.
