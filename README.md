# Mobilefy VR 0.10 Alpha

**Novo na 0.10 (não testado em celular):** ícones próprios, janela de vidro, dica de clique.

# Mobilefy VR 0.9 Alpha

**Novo na 0.9 (não testado em celular):** Modo rápido em Configurações (uma mão).

# Mobilefy VR 0.8 Alpha

**Novo na 0.8 (não testado em celular):** fluxo óptico leva a mão até a imagem mais nova da câmera sem esperar o modelo; menos suavização na tela. O número "IA ms" no menu é o tempo do modelo, não o atraso percebido.

# Mobilefy VR 0.7 Alpha

**Novo na 0.7 (não testado em celular):** a gota é o ponteiro de janelas e teclado; teclado abre ao tocar em campo de texto; menu redesenhado com busca, cartões e barra com atalhos.

# Mobilefy VR 0.6 Alpha (projeto NOVA XR)

**Novo na 0.6 (ainda não testado em celular):** mãos com contorno e cursor em gota; movimento atualizado a cada quadro; imagem de rastreamento processada antes do passthrough; ambientes (estação, montanhas, neon, grade); teclado dentro do VR; tiro ao alvo com a mão em forma de arma; ícone novo. Controles virtuais removidos.

Os arquivos ControllerModel, Predict e BrowserActivity foram removidos; trechos abaixo sobre eles são histórico.

# NOVA XR 0.5 Alpha

**Novo na 0.5:** rastreamento na GPU (volta para CPU se falhar), conversão de imagem mais rápida, grande angular quando disponível, mão não pisca em falhas curtas, mesa e caixas só no Sandbox, passthrough com mais resolução, zoom e contraste, ajustes salvos. A 0.4 rodou no celular (61 FPS, 232 ms de atraso); a 0.5 ainda não foi testada.

**Novo na 0.4 (não compilado nem testado em celular):** YouTube, Instagram e Google em janela dentro do VR (sites oficiais, permissão de internet); pinça toca e arrasta para rolar; botão Aa abre a página fora do VR para digitar e entrar na conta; Netflix abre o app instalado, fora do VR.

**Novo na 0.3:** controles traçados sobre a imagem de referência, com os logotipos; brilho especular; previsão de movimento das mãos; resolução dinâmica. Ainda não compilada nem testada em celular.

**Novo na 0.2:** controles 3D (branco à direita, preto à esquerda), biblioteca com barra inferior, passthrough ligado ao abrir, ajuste de brilho. A lista de situação abaixo é da 0.1; os controles de blocos foram substituídos. A compilação da 0.1 funcionou no GitHub; a 0.2 ainda não foi compilada nem testada em celular.

X e Y aparecem no controle, mas ainda não têm gesto.
*Virtual Reality. Beyond Limits.*

App Android nativo em Java: OpenGL ES 2, Camera2, sensores e MediaPipe Hand Landmarker (no aparelho). Sem root. Android 8 ou superior.

## Gerar o APK (grátis, no GitHub)
1. Crie um repositório no GitHub e envie o CONTEÚDO desta pasta (inclusive `.github`).
2. Abra a aba **Actions** > **Compilar APK** > **Run workflow**.
3. Ao terminar, baixe o artefato **NovaXR-apk**, extraia e instale `app-debug.apk` (permita instalar de fontes desconhecidas).
4. Se falhar, copie o erro do log e envie para correção.

No PC: abra no Android Studio (JDK 17) e use Build > Build APK.
O modelo de mãos é baixado automaticamente na compilação.

## Uso
- Abra, permita a câmera e coloque no VR Box com a **lente traseira descoberta**.
- Pinça (polegar + indicador): selecionar / pegar. Punho: agarrar. Abrir: soltar.
- Palma para cima por 0,7 s: abre ou fecha o menu.
- Pinça na barra do título: arrasta a janela. Duas mãos na mesma caixa: redimensiona.
- Volume +: menu. Volume -: recentrar. Voltar: saída de emergência.
- Se o VR Box não der acesso aos botões, use os gestos.
- Use sentado ou em área livre. Não há detecção de obstáculos.

## Estrutura
- `app/src/main/java/com/novaxr/core/`: gestos, filtro, profundidade, cabeça, física (testável sem Android)
- `app/src/main/java/com/novaxr/`: câmera, MediaPipe, renderização, janela, atividade
- `tests/CoreTest.java`: `javac -d out app/src/main/java/com/novaxr/core/*.java tests/CoreTest.java && java -cp out CoreTest`

## Situação
**Escrito (ainda NÃO testado em celular):** estéreo com distorção simples ajustável; 3DoF e recentrar; IPD e FOV; câmera; 2 mãos com 21 pontos e suavização; esqueleto em 4 cores; controles virtuais de blocos com A/B ou X/Y (pinça com médio/anelar), gatilho (pinça), grip (punho) e analógico (só animação, com pinça do mínimo); mãos invisíveis; passthrough; menu com relógio, bateria, FPS e latência; aviso de superaquecimento; sandbox.

**Pendente:** mãos realistas; calibração automática; perfil oficial Cardboard (QR do visor); 6DoF/ARCore; gestos personalizados; botões dos controles ligados a ações; analógico funcional; biblioteca de apps, notificações, ambientes e animações; brilho/contraste; fixar objetos; resolução dinâmica, sombras, ajuste manual de câmera/FPS; NOVA Combat; NOVA Cinema; NOVA PC VR.

**Limitações:** uma única câmera estima a profundidade (aproximada); o passthrough não é alinhado aos olhos; mãos fora do campo da câmera não são rastreadas; 90 FPS depende da tela do aparelho.

## Relatório de testes
- Lógica sem Android: 24 testes (ver `tests/CoreTest.java`). Na primeira execução 2 falharam (orientação invertida e seleção da caixa errada); foram corrigidos.
- Manifest e logotipo: XML válido.
- Código Android: **não compilado** (Android SDK e repositórios Google bloqueados no ambiente de desenvolvimento). APK não gerado. Nada testado em aparelho.
