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

## Lançamento de custos pelo MCP

No Codex Remote, o MCP roda por stdio dentro do environment Cloud e chama o Bill pela API HTTPS autenticada. O environment precisa fornecer `BILL_MCP_TOKEN` ao processo MCP. A API autenticada `/api/mcp/categories` e `/api/mcp/costs` também permanece para a integração Bill já conectada ao ChatGPT. Essas rotas só listam categorias e criam despesas, sem acesso direto ao MongoDB, edição ou exclusão.

No Coolify, `BILL_MCP_TOKEN` precisa estar configurado como segredo de runtime do Bill. No environment Codex `bill`, configure a mesma variável como valor remoto para o processo MCP. O arquivo `.codex/config.toml` permite o nome da variável ao processo remoto, sem incluir o valor. `BILL_API_URL` não é necessário. Não salve o token no repositório.

No Codex Remote, abra o projeto Bill e peça algo como “Lança R$ 5 em Transporte”. Sem mês e ano explícitos, o Bill aplica a referência mensal padrão, incluindo a regra de corte do dia 12. O environment remoto pode executar o Codex e fornecer a variável de autenticação. O app móvel do ChatGPT não oferece atualmente conexão a servidores MCP personalizados, conforme a documentação da OpenAI. Uma integração criada no ChatGPT web não deve ser presumida disponível no celular.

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
