# Como alterar a integração Bill Custos

Este guia cobre alterações nas ferramentas usadas pelo ChatGPT no celular. A publicação envolve o Bill na VPS e, quando a lista ou o contrato das ferramentas muda, a republicação do Site Bill Custos para atualizar o plugin.

## Onde cada parte fica

| Componente | Local | Responsabilidade |
| --- | --- | --- |
| MCP do Bill | `src/main/java/com/bill/controller/RemoteMcpController.java` | Anuncia ferramentas em `tools/list`, recebe `tools/call`, valida argumentos e chama os serviços. |
| Regra de negócio | `src/main/java/com/bill/service/` | Consulta e grava custos e categorias. |
| Banco | `src/main/java/com/bill/repository/` e `model/` | Acesso ao MongoDB e entidades. |
| Mês vigente | `src/main/java/com/bill/util/ReferenceMonthUtils.java` | Até o dia 12 inclusive usa o mês civil, a partir do dia 13 usa o seguinte. |
| Site Bill Custos | [Site privado](https://bill-custos.giftedbowl128.chatgpt.site/) | Hospeda o adaptador MCP e fornece o plugin ao ChatGPT. |
| Fonte do Site | Repositório Git próprio do Sites, arquivo `dist/server/index.js` | Encaminha `tools/list` e `tools/call` ao Bill. O arquivo não está neste repositório. |
| Produção | GitHub `Emanuelmeira/bill`, branch `master`, GitHub Actions e Coolify | Testa e publica o Bill na VPS. |

O ambiente Cloud do Codex é independente do uso pelo celular. Não é necessário para esse fluxo.

## O que precisa ser publicado

| Alteração | Bill na VPS | Site Bill Custos |
| --- | --- | --- |
| Regra interna, filtro ou correção sem mudar o contrato da ferramenta | Publicar | Normalmente não precisa republicar. |
| Nova ferramenta, remoção, nome, descrição ou parâmetros | Publicar | **Republicar depois que a VPS anunciar o contrato novo.** A republicação atualiza as ferramentas do plugin. |
| URL, autenticação ou lógica de encaminhamento da ponte | Conforme a mudança | Alterar o adaptador no repositório do Site e publicar. |
| Rotação do token | Atualizar segredo no Coolify | Atualizar o segredo correspondente no Site e validar a conexão. |

## Procedimento

1. Implemente a regra no serviço ou repositório apropriado. No controller MCP, implemente a chamada e atualize o anúncio em `tools()`. Prefira reutilizar as regras da aplicação, como `ReferenceMonthUtils` para o mês vigente.
2. Adicione testes em `RemoteMcpControllerTest.java`, incluindo autenticação, argumentos inválidos e o resultado esperado. Execute `mvn -DskipDocker=true test` e `git diff --check`.
3. Publique os arquivos do Bill em `master` pelo fluxo do GitHub Actions e Coolify. Confira os jobs de teste e deploy e verifique a versão efetivamente carregada na VPS. O sucesso do webhook sozinho não comprova a atualização.
4. Consulte `POST https://maatbalance.com.br/mcp` com `tools/list`, usando o token protegido. Confira nome, descrição e esquema dos argumentos. Teste `tools/call` com uma operação de leitura. Não registre despesas fictícias em produção.
5. Se o contrato mudou, abra o projeto **Bill Custos** no Sites. Preserve o ID e o acesso privado. O adaptador atual encaminha a lista dinamicamente, portanto geralmente não exige alteração de código. Se houver lista fixa, filtro ou tradução de argumentos, ajuste `dist/server/index.js` no repositório do Site antes de publicar.
6. Republique o Site existente. No Codex, use as ferramentas Sites para localizar o projeto, abrir o repositório privado pelo fluxo da skill `sites`, preparar o pacote do commit e chamar `sites_save_version_and_deploy_private`. Acompanhe `sites_get_deployment_status` até `succeeded` e confira `has_mcp`. Republicar após a VPS atualizar permite que o Sites consulte a lista nova e atualize o plugin conectado.
7. Verifique a ferramenta em uma nova conversa com Bill Custos. Se a lista continuar antiga, confira o Site publicado e a conexão do plugin. A documentação do Sites orienta abrir Plugins → Personal → Created by you e conectar o plugin se necessário. Uma conversa já aberta pode manter ferramentas antigas.

## Segurança e diagnóstico

- O segredo `BILL_MCP_TOKEN` deve existir no runtime do Bill no Coolify e no ambiente protegido do Site. Nunca copie seu valor para Git, logs, capturas ou respostas.
- O Site recebe chamadas autenticadas pela plataforma. Uma requisição anônima ao `/mcp` do Site pode retornar 401. Isso sozinho não indica falha.
- Se a VPS lista a ferramenta e o ChatGPT não a conhece, confira a republicação do Site e a atualização do plugin. Se o ChatGPT conhece a ferramenta e a consulta retorna dados errados, confira a regra no Bill e o mês retornado.
- A consulta `listar_custos_categoria` usa o mês de referência vigente. Depois do dia 12, em dezembro, consulta janeiro do ano seguinte.

## Checklist de entrega

- [ ] Regra e contrato atualizados com testes passando.
- [ ] VPS responde com a versão e a lista esperadas.
- [ ] Consulta real de leitura validada sem expor dados financeiros.
- [ ] Site republicado quando o contrato mudou, com MCP ativo e acesso privado.
- [ ] Ferramenta verificada no ChatGPT ou limitação da verificação informada.
