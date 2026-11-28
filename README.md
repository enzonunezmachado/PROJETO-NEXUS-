# NEXUS — Centro de Comando Pessoal Android

> **Offline-first | Zero dados fictícios | Controle total da sua vida**

O **NEXUS** é um aplicativo Android nativo (Kotlin + Jetpack Compose + Room) desenvolvido para unificar tarefas, finanças, eventos e agenda em um único centro de comando sem backend proprietário ou rastreamento.

---

## 🤖 Guia para Desenvolvedores e Modelos de IA (ChatGPT, Claude, Gemini)
Toda a documentação oficial, arquitetura de UX, modelo de dados e diretrizes de desenvolvimento estão centralizadas e enxutas na pasta [`docs/`](./docs/README.md):

* 📋 [`docs/README.md`](./docs/README.md) — **Protocolo de Leitura Mínima e Diretrizes para IAs**
* 📱 [`docs/01_VISAO_E_UX.md`](./docs/01_VISAO_E_UX.md) — As 5 abas (`Hoje`, `Agenda`, `Tarefas`, `Planos`, `Dinheiro`) e arquitetura de telas
* 🗄️ [`docs/02_MODELO_DE_DADOS.md`](./docs/02_MODELO_DE_DADOS.md) — 28 tabelas Room v8, DAOs, entidades e migrações
* ⚖️ [`docs/03_REGRAS_DE_NEGOCIO.md`](./docs/03_REGRAS_DE_NEGOCIO.md) — Recorrência temporal, proteção financeira e contratos
* 🎮 [`docs/04_ESTADO_ATUAL_E_BUGS.md`](./docs/04_ESTADO_ATUAL_E_BUGS.md) — "Save Game" do projeto, status de testes e histórico de correções
* 💡 [`docs/05_IDEIAS_E_BACKLOG.md`](./docs/05_IDEIAS_E_BACKLOG.md) — Caderno vivo de novas ideias em linguagem natural

> *Nota histórica: O inventário legado extenso pré-refatoração está preservado na branch Git `archive/documentacao-legada-completa`.*

---

## 🛠️ Stack Tecnológica
* **Linguagem:** Kotlin 2.1.0
* **UI:** Jetpack Compose + Material 3 (Monocromático sóbrio)
* **Banco de Dados:** Room 2.6.1 (SQLite local v8)
* **Widgets:** Jetpack Glance
* **CI/CD:** GitHub Actions (Build & Testes automatizados)
