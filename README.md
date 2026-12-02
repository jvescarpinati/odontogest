# 🦷 OdontoGest

> Sistema de gerenciamento para consultórios odontológicos.

Trabalho Final da disciplina **Processo de Desenvolvimento de Software**, do Bacharelado em Sistemas de Informação da **Universidade Federal de Uberlândia (UFU)**.

---

## 📌 Sobre o projeto

O OdontoGest apoia o trabalho de dentistas e recepcionistas. O sistema reúne o cadastro de pacientes, a anamnese, a agenda, os planos de tratamento, o controle de pagamentos, a emissão de documentos e os alertas de retorno.

## ✨ Funcionalidades

- [x] **US01:** cadastro, edição e busca de pacientes por nome ou CPF
- [x] **US02:** anamnese, com destaque para alergias e alertas graves
- [x] **US03:** planos de tratamento em etapas, com reordenação e remoção durante a elaboração
- [x] **US04:** agendamento, confirmação, remarcação e cancelamento de consultas, com bloqueio de conflitos de horário, inclusive em agendamentos simultâneos
- [x] **US05:** progresso do tratamento e linha do tempo da evolução clínica
- [x] **US06:** valor, desconto, parcelas, baixa de pagamentos e identificação de atrasos
- [x] **US07:** emissão de atestados, receitas e orientações pós-operatórias em PDF
- [x] **US08:** alertas de retorno e de manutenção ortodôntica, com registro de contatos

### Não implementado nesta versão

- [ ] Autenticação e perfis de acesso (dentista e recepção)
- [ ] Catálogo de procedimentos e valores (hoje, o procedimento é um texto livre em cada etapa, e o valor é definido para o plano inteiro)

> ⚠️ Como o sistema não tem login, use apenas dados fictícios e não publique esta versão na internet.

## 🛠️ Tecnologias

| Camada | Tecnologias |
|--------|-------------|
| Frontend | React 19 e Vite 6 |
| Backend | Java 17, Spring Boot 3.3.5, Spring Data JPA e Maven |
| Banco de dados | PostgreSQL |
| Geração de PDF | OpenPDF |
| Testes | Spring Boot Test, H2, Vitest e Testing Library |

## 🚀 Como executar

### Pré-requisitos

- Git
- JDK 17 e Maven
- Node.js 18 ou mais novo e npm
- PostgreSQL em execução na porta 5432

### 1. Baixe o projeto

```bash
git clone https://github.com/jvescarpinati/odontogest.git
cd odontogest
```

### 2. Prepare o banco de dados

No PostgreSQL, crie o banco:

```sql
CREATE DATABASE dentista;
```

Em `backend/src/main/resources/application.properties`, ajuste o usuário e a senha do banco. Não envie sua senha pessoal para o repositório.

O Hibernate cria ou atualiza as tabelas quando o backend é iniciado. Os scripts da pasta `database/` servem como referência e não precisam ser executados.

### 3. Inicie o backend

A partir da raiz do projeto:

```bash
cd backend
mvn spring-boot:run
```

A API fica disponível em `http://localhost:8080`.

### 4. Inicie o frontend

Em outro terminal, a partir da raiz do projeto:

```bash
cd frontend
npm install
npm run dev
```

Acesse `http://localhost:5173` no navegador.

## 🧪 Testes

Para executar os testes do backend, a partir da raiz do projeto:

```bash
cd backend
mvn test
```

Para executar os testes do frontend, em outro terminal e também a partir da raiz:

```bash
cd frontend
npm install
npm test
```

Os testes de integração do backend usam o banco H2 em memória e não dependem do PostgreSQL.

## 📁 Estrutura do repositório

```text
├── backend/     # API REST e testes em Java
├── frontend/    # interface em React e testes
├── database/    # scripts SQL de referência
└── README.md
```

## 👥 Equipe: Grupo 20

- João Gabriel Neubern Osório Soares (Scrum Master)
- João Vitor Silva Escarpinati
- Melissa Oliveira Nobre
- Otávio Cortes Franco (Product Owner)
- Pedro Henrique Santana de Aragão
- Yan Braga Melo
