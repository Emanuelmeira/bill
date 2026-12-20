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

## Integração MCP com Codex

O servidor MCP local em `mcp/` permite ao Codex listar categorias e registrar despesas no Bill remoto. A API de escrita fica em `/api/mcp` e exige `BILL_MCP_TOKEN`.

1. No Coolify, configure `BILL_MCP_TOKEN` como um segredo aleatório longo no serviço Bill e faça o deploy da versão que contém esta integração.
2. No computador onde o Codex roda, salve o mesmo token em `~/.config/bill/mcp-token`, com permissões de leitura apenas para seu usuário. Opcionalmente, defina `BILL_API_URL` e `BILL_MCP_TOKEN` no ambiente. Não coloque o token no repositório.
3. Confirme que Python 3 está disponível. O servidor usa somente a biblioteca padrão, sem instalação de dependências.
4. Abra o repositório como projeto confiável no Codex. `.codex/config.toml` registra o MCP `bill` para esta pasta.
5. Peça algo como “Lança R$ 5 em Transporte”. O Codex deve consultar as categorias e chamar a ferramenta de lançamento. Sem mês/ano, o Bill aplica sua referência mensal padrão (incluindo a regra de corte do dia 12).

O endpoint só permite listar categorias e criar despesas. Ele não oferece edição, exclusão nem acesso direto ao MongoDB. O processo MCP transmite o token ao Bill via HTTPS.

### Conectar ao ChatGPT ou Codex Cloud

O endpoint remoto MCP é `https://maatbalance.com.br/mcp`. Em um cliente que permita adicionar um MCP remoto, configure autenticação Bearer e use o token gerado em `~/.config/bill/mcp-token`. O token também está registrado como segredo de runtime no Coolify para sobreviver a novos deploys.

No ChatGPT, conexões MCP personalizadas dependem da disponibilidade de Apps no plano/workspace e são adicionadas pela interface web em Apps. Depois de instalar/conectar o app, ele pode ser selecionado em conversas compatíveis no celular. Uma configuração MCP local do Codex não é compartilhada com o Codex Cloud nem com o ChatGPT web.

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
