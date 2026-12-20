# Bill - Controle de Custos

Aplicação web para controle de custos pessoais, substituindo planilhas.

## Funcionalidades

- Lançar custos por categoria (valor, categoria, comentário)
- Dashboard com todos os custos organizados por categoria e mês
- Editar e excluir custos lançados
- Total por categoria e total geral
- Gerenciar categorias (adicionar/remover)
- Parcelamento de custos (até 48x)
- Lançamento retroativo por mês
- API JSON para consulta de custos
- Controle PJ com receita, imposto, INSS, pró-labore, contabilidade e lucro calculado
- Histórico PJ de 12 meses, edição de lançamentos e consulta a períodos anteriores
- Lembretes trimestrais em março, junho, setembro e dezembro, controle de envio e resumo CSV

## Visão geral: lançamento de custos pelo celular

Para modificar a integração e atualizar o plugin, consulte o [guia de alterações e publicação](docs/alteracoes-mcp-chatgpt.md).

O lançamento pelo ChatGPT no celular usa a integração privada **Bill Custos**. O pedido passa por uma ponte hospedada no ChatGPT Site e chega ao servidor MCP remoto do Bill, publicado na VPS. O ambiente Cloud do Codex não participa desse fluxo.

```text
ChatGPT no celular
    │ pedido em linguagem natural
    ▼
Plugin privado Bill Custos
    │ disponibiliza as ferramentas MCP na conversa
    ▼
Adaptador MCP hospedado no ChatGPT Site
    │ encaminha a chamada e autentica com BILL_MCP_TOKEN
    ▼ HTTPS + JSON-RPC
Bill na VPS — https://maatbalance.com.br/mcp
    │ valida o token e executa a ferramenta
    ▼
CategoryService / CostService
    │ lê categorias ou grava a despesa
    ▼
MongoDB do Bill
```

### Componentes e responsabilidades

- **ChatGPT no celular** interpreta o pedido e, quando a ferramenta está disponível na conversa, solicita a operação. Exemplo: “Lança R$ 5 em Transporte”.
- **Plugin privado Bill Custos** apresenta a integração ao ChatGPT e suas ferramentas. É a entrada para usar o Bill na conversa móvel.
- **Adaptador no ChatGPT Site** faz a ponte entre o formato de integração do Site e o endpoint MCP do Bill. Encaminha as chamadas `tools/list` e `tools/call` à VPS e inclui a autenticação. O código publicado desse adaptador é hospedado no Site e não faz parte deste repositório.
- **MCP remoto do Bill na VPS** é implementado em `src/main/java/com/bill/controller/RemoteMcpController.java`, no endpoint `POST /mcp`. Ele valida o cabeçalho `Authorization: Bearer ...`, anuncia as ferramentas e processa as chamadas.
- **Serviços do Bill** aplicam a lógica da aplicação. `listar_categorias` consulta as categorias. `lancar_despesa` valida valor, categoria, mês, ano e parcelas, e cria a despesa por meio de `CostService`.
- **MongoDB** persiste os dados do Bill. O adaptador do Site não é o banco de dados e não substitui a aplicação.
- **Codex Cloud environment `bill`** é separado. Pode servir para tarefas de desenvolvimento no Codex Cloud, mas não é necessário para registrar custos pelo ChatGPT no celular.

### Ferramentas disponíveis

- `listar_categorias` retorna as categorias cadastradas para que a despesa use uma opção válida.
- `listar_custos_categoria` recebe `categoria` (nome ou ID) e retorna os lançamentos e o total do mês de referência vigente do Bill. Até o dia 12 inclusive usa o mês civil; a partir do dia 13 usa o mês seguinte, como na página Gastos.
- `lancar_despesa` recebe `valor` e `categoria`, com `comentario`, `mes`, `ano` e `parcelas` opcionais. Sem mês e ano, o Bill usa sua referência mensal padrão, incluindo a regra de corte do dia 12. O limite de parcelas é de 1 a 48.

### Segredo e segurança

`BILL_MCP_TOKEN` protege o acesso ao endpoint. O Bill na VPS precisa ter o token configurado como segredo de runtime no Coolify. O adaptador hospedado no Site também precisa receber o mesmo valor como segredo para autenticar as chamadas. Não coloque o valor do token neste repositório, no README, no código do adaptador ou em capturas de tela. A variável no environment Cloud do Codex é independente e não é usada pelo fluxo móvel.

O endpoint `/mcp` executa somente as ferramentas anunciadas pelo controller. Ele não oferece acesso direto ao MongoDB, nem ferramentas MCP para editar ou excluir despesas.

## Controle de deploy

O GitHub Actions executa os testes a cada push. A publicação no Coolify exige que o último commit do push para `master` contenha `[deploy]` na mensagem e que a variável de repositório `COOLIFY_DEPLOY_ENABLED` esteja definida como `true`.

```bash
git commit -m "Atualiza documentação"
git commit -m "Corrige consulta MCP [deploy]"
```

O primeiro exemplo executa somente os testes. O segundo autoriza a publicação após os testes. Para bloquear todos os deploys, defina `COOLIFY_DEPLOY_ENABLED` como `false` nas configurações do GitHub. Na execução manual do workflow, a opção `deploy` também precisa ser marcada e a variável geral deve estar habilitada.

## Tecnologias

- **Backend:** Java 21 + Spring Boot 3.4
- **Banco de dados:** MongoDB (via Docker)
- **Templates:** Thymeleaf
- **Frontend:** HTML, CSS, JS (sem frameworks)

## Pré-requisitos

- Java 21+
- Maven 3.9+
- Docker e Docker Compose

## Como rodar (desenvolvimento)

1. Suba o MongoDB:
```bash
docker compose up mongodb -d
```

2. Compile e inicie a aplicação:
```bash
BILL_ADMIN_USERNAME=admin BILL_ADMIN_PASSWORD='sua-senha' mvn spring-boot:run -DskipDocker
```

Acesse: [http://localhost:8080](http://localhost:8080)

## Build + Docker

O `mvn package` compila o projeto e cria a imagem Docker automaticamente:
```bash
mvn clean package -DskipTests
```

Isso gera as imagens `emmitmeira/bill:1.2.4` e `emmitmeira/bill:latest`.

A sessão autenticada dura até 30 dias sem inatividade e o navegador mantém o cookie pelo mesmo prazo.

### Rodar tudo via Docker Compose

Compile e suba a aplicação local com MongoDB (os dados ficam no volume `mongo-data`):

```bash
mvn clean package -DskipDocker
docker compose up -d --build
```

Acesse [http://localhost:8081/pj](http://localhost:8081/pj) para abrir o **Controle PJ**.
A porta pode ser alterada com `BILL_PORT`. O login usa as credenciais configuradas no projeto;
`BILL_ADMIN_USERNAME` e `BILL_ADMIN_PASSWORD` permitem substituí-las.

Na tela PJ, cada mês tem um lançamento, e salvar novamente no mesmo mês atualiza os valores.
O lucro é receita menos imposto, INSS, pró-labore e contabilidade; descontos vazios valem zero.
O histórico exibe o mês atual e os 11 anteriores, com opção de consultar períodos anteriores.
Os trimestres seguem jan–mar, abr–jun, jul–set e out–dez. O aviso começa no último mês de cada
trimestre e permanece até a marcação de envio. É necessário lançar os três meses para marcar
como enviado ou baixar o CSV. Alterar ou excluir valores já enviados sinaliza a revisão do envio.
O envio à contadora é manual: o sistema apenas disponibiliza o resumo e registra a marcação.

Para a composição de produção já existente:

```bash
BILL_ADMIN_USERNAME=admin BILL_ADMIN_PASSWORD='sua-senha' docker compose -f docker-compose.prod.yml up -d
```

### Push para Docker Hub

```bash
# Build com o nome do seu repositório
mvn clean package -DskipTests -Ddocker.image.name=SEU_USUARIO/bill

# Push
docker push SEU_USUARIO/bill:1.0.0
docker push SEU_USUARIO/bill:latest
```

### Compilar sem Docker

```bash
mvn clean package -DskipTests -DskipDocker
```

## Estrutura do projeto

```
src/main/java/com/bill/
├── BillApplication.java        # Classe principal
├── config/DataSeeder.java      # Seed de categorias padrão
├── model/                      # Entidades MongoDB
├── repository/                 # Repositórios Spring Data
├── service/                    # Lógica de negócio
├── controller/                 # Controllers MVC + API REST
├── dto/                        # Objetos de transferência
└── util/                       # Utilitários (formatação)
```
