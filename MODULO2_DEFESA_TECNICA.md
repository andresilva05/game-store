# 🎓 Guia de Apresentação & Defesa Técnica — Módulo 2 (Autenticação, Usuários & Segurança)

> **Módulo:** 2 — Autenticação, Usuários & Segurança  
> **Disciplina:** WEB 2 (Java EE Web) — 4º Semestre / TSI - IFSP  
> **Responsável:** Davi  
> **Tecnologias:** Jakarta EE 10 (Java 21), Servlets 6.0, `@WebFilter`, `@WebListener`, JSTL 3.0, Expression Language (EL), BCrypt (`jbcrypt`), HikariCP, MySQL 8.0, JUnit 5.

---

## 📌 1. Visão Geral do que foi Construído

O **Módulo 2** é a camada de identidade e controle de acesso da **GameStore**. Ele permite que qualquer visitante navegue pela vitrine e monte o carrinho, mas garante que apenas usuários autenticados finalizem compras e visualizem seus códigos PIN, e que apenas administradores acessem a área administrativa.

**Entregas alinhadas à especificação de WEB 2:**
1. **Cadastro de Clientes (`/cadastro`):** Valida nome, e-mail e senha, impede e-mail duplicado, salva a senha como hash **BCrypt** e fixa o perfil `CLIENTE`.
2. **Login e Logout (`/login` e `/logout`):** Autentica credenciais, inicia a sessão HTTP com o usuário sanitizado (sem senha) e encerra a sessão com segurança no logout.
3. **Proteção de Rotas (`AuthenticationFilter` com `@WebFilter`):** Intercepta rotas privadas (`/checkout`, `/meus-pedidos`, `/admin`, `/admin/*`), redireciona usuários anônimos para `/login` e bloqueia clientes comuns em `/admin/*` com HTTP `403`.
4. **Ciclo de Vida e Auditoria (`SessionListener` e `AppContextListener` com `@WebListener`):** Contabiliza sessões ativas, registra logs de auditoria de login/logout e fecha o pool **HikariCP** no desligamento da aplicação.

---

## 🏛️ 2. Arquitetura em Camadas (Fluxo da Aplicação)

```mermaid
sequenceDiagram
    autonumber
    actor User as Usuário
    participant Filter as AuthenticationFilter
    participant Ctrl as LoginServlet
    participant Svc as UsuarioService
    participant DAO as UsuarioDAO
    participant DB as MySQL

    User->>Filter: GET /meus-pedidos (sem login)
    Filter-->>User: Salva urlDestino na sessão e redireciona para /login
    User->>Ctrl: POST /login (email e senha)
    Ctrl->>Svc: autenticar(email, senha)
    Svc->>DAO: buscarPorEmail(emailNormalizado)
    DAO->>DB: SELECT com PreparedStatement
    DB-->>DAO: Registro do usuário (com hash BCrypt)
    Svc->>Svc: Valida hash com BCrypt.checkpw e remove senha
    Svc-->>Ctrl: Usuario sanitizado (semSenha)
    Ctrl->>Ctrl: changeSessionId() e grava usuarioLogado na HttpSession
    Ctrl-->>User: Padrão PRG - sendRedirect(/meus-pedidos)
    User->>Filter: GET /meus-pedidos (autenticado)
    Filter-->>User: Libera requisição via chain.doFilter()
```

---

## 🎤 3. Roteiro de Apresentação ao Vivo (2 a 3 minutos)

**Credenciais de demonstração do banco (`src/main/resources/database.sql`):**
- **Cliente:** `cliente@gamestore.com` / `cliente123`
- **Admin:** `admin@gamestore.com` / `admin123`

| Passo | Ação na Tela | O que Falar para o Professor |
| :---: | :--- | :--- |
| **1** | Tentar acessar `/meus-pedidos` sem estar logado | *"Professor, fiquei responsável pelo Módulo 2 de Autenticação e Segurança. Ao tentar acessar uma rota privada sem login, o `AuthenticationFilter` intercepta a requisição, salva a URL de destino na sessão e redireciona para `/login`."* |
| **2** | Clicar em **Criar Conta** (`/cadastro`) e tentar cadastrar `cliente@gamestore.com` | *"No cadastro, se eu tentar usar um e-mail que já existe — mesmo mudando maiúsculas/minúsculas ou colocando espaços — o `UsuarioService` bloqueia com `RegraNegocioException`. Depois cadastro um e-mail novo para mostrar o PRG redirecionando ao login."* |
| **3** | Fazer login com `cliente@gamestore.com` / `cliente123` | *"No login, a senha é verificada contra o hash BCrypt salvo no MySQL. Ao autenticar, o `LoginServlet` troca o ID da sessão com `changeSessionId()` e já redireciona para `/meus-pedidos`, que era a rota tentada antes."* |
| **4** | Tentar acessar `/admin/produtos` logado como cliente | *"Mesmo autenticado, como o perfil é `CLIENTE`, o `AuthenticationFilter` bloqueia o acesso, devolve HTTP `403 Forbidden` e encaminha para a página `acesso-negado.jsp`."* |
| **5** | Clicar em **Sair**, testar o botão Voltar e entrar como `admin@gamestore.com` | *"O botão Sair faz um `POST /logout` que invalida a sessão. Com os headers `no-cache`, o botão Voltar não reabre telas privadas. Entrando como `ADMIN`, o menu Painel Admin aparece na navbar e o filtro libera `/admin/produtos`."* |

---

## ❓ 4. As 7 Perguntas do Professor com Respostas & Trechos de Código

### Pergunta 1: *"Como você protegeu as rotas privadas e diferenciou Cliente de Admin?"*
> **Resposta:**  
> *"Usei o `AuthenticationFilter` anotado com `@WebFilter` cobrindo `/checkout`, `/meus-pedidos`, `/admin` e `/admin/*`. Primeiro ele verifica se existe `usuarioLogado` na sessão: se não existir, salva a URL de destino e redireciona para `/login`. Se o usuário estiver logado mas tentar acessar `/admin/*` sem ter papel `ADMIN`, o filtro retorna status HTTP `403` e faz `forward` para `acesso-negado.jsp` dentro de `/WEB-INF/views/`."*

**Trecho no Código:** `AuthenticationFilter.java`
```java
@WebFilter(
        filterName = "AuthenticationFilter",
        urlPatterns = {"/checkout", "/meus-pedidos", "/admin", "/admin/*"}
)
public class AuthenticationFilter implements Filter {
    // ...
    if (usuarioLogado == null) {
        // salva urlDestino e mensagemErro na sessão
        httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
        return;
    }

    if (isRotaAdmin(caminhoRelativo) && !usuarioLogado.isAdmin()) {
        httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
        httpRequest.getRequestDispatcher(VIEW_ACESSO_NEGADO).forward(httpRequest, httpResponse);
        return;
    }

    chain.doFilter(request, response);
}
```

---

### Pergunta 2: *"Como a senha do usuário é armazenada? Ela fica em texto puro no banco ou na sessão?"*
> **Resposta:**  
> *"Nunca fica em texto puro. No cadastro, o `UsuarioService` gera o hash da senha usando **BCrypt** com custo 10 (que já inclui um salt aleatório por senha). No login, comparamos com `BCrypt.checkpw`. Além disso, antes de devolver o objeto `Usuario` para o Servlet gravar na `HttpSession`, chamamos `usuario.semSenha()`, garantindo que nem o hash vá para a sessão ou para as JSPs."*

**Trecho no Código:** `UsuarioService.java`
```java
String senhaHash = BCrypt.hashpw(senha, BCrypt.gensalt(BCRYPT_COST));
// Cadastro público sempre cria contas com perfil CLIENTE (previne escalação de privilégio)
Usuario novoUsuario = new Usuario(nomeLimpo, emailNormalizado, senhaHash, PapelUsuario.CLIENTE);
// ...
return novoUsuario.semSenha();
```

---

### Pergunta 3: *"Como você garantiu a regra de não permitir e-mail duplicado nem cadastro como Admin?"*
> **Resposta:**  
> *"Essa regra mora toda no `UsuarioService`. Antes de consultar o banco, normalizamos o e-mail com `trim()` e minúsculas (`toLowerCase`), evitando que `Davi@email.com` e `davi@email.com` sejam tratados como contas distintas. Verificamos com `usuarioDAO.existePorEmail()` e ainda temos a constraint `UNIQUE` no MySQL como segunda camada — em caso de concorrência, capturamos `SQLIntegrityConstraintViolationException` e convertemos em `RegraNegocioException`. Já o perfil é fixado no servidor como `PapelUsuario.CLIENTE`, impedindo escalação de privilégio pelo formulário."*

**Trecho no Código:** `UsuarioService.java`
```java
if (usuarioDAO.existePorEmail(emailNormalizado)) {
    throw new RegraNegocioException("Já existe uma conta cadastrada com este e-mail.");
}

Usuario novoUsuario = new Usuario(nomeLimpo, emailNormalizado, senhaHash, PapelUsuario.CLIENTE);

try {
    usuarioDAO.salvar(novoUsuario);
} catch (DataAccessException e) {
    if (e.getCause() instanceof SQLIntegrityConstraintViolationException) {
        throw new RegraNegocioException("Já existe uma conta cadastrada com este e-mail.", e);
    }
    throw e;
}
```

---

### Pergunta 4: *"Para que servem o `SessionListener` e o `AppContextListener`?"*
> **Resposta:**  
> *"O `SessionListener` usa `@WebListener` e implementa `HttpSessionListener` (contabiliza sessões ativas de forma thread-safe com `AtomicInteger` e publica no `ServletContext`) e `HttpSessionAttributeListener` (gera logs de auditoria toda vez que `usuarioLogado` entra ou sai da sessão). Já o `AppContextListener` inicializa esse contador ao subir a aplicação e fecha o pool de conexões **HikariCP** quando o servidor encerra."*

**Trecho no Código:** `SessionListener.java`
```java
@WebListener
public class SessionListener implements HttpSessionListener, HttpSessionAttributeListener {
    private static final AtomicInteger SESSOES_ATIVAS = new AtomicInteger(0);

    @Override
    public void sessionCreated(HttpSessionEvent se) {
        int total = SESSOES_ATIVAS.incrementAndGet();
        atualizarContadorNoContexto(se.getSession(), total);
    }

    @Override
    public void attributeAdded(HttpSessionBindingEvent event) {
        if (SessionAttributes.USUARIO_LOGADO.equals(event.getName()) && event.getValue() instanceof Usuario usuario) {
            LOGGER.info("Auditoria de login: usuário '{}' (papel={}) autenticado...", usuario.getEmail(), usuario.getPapel());
        }
    }
}
```

---

### Pergunta 5: *"Como o Padrão PRG (Post-Redirect-Get) funciona no Login, Cadastro e Logout?"*
> **Resposta:**  
> *"Sempre que um `POST` é concluído com sucesso, fazemos `response.sendRedirect(...)` para evitar que um F5 reenvie o formulário. No cadastro, gravamos a mensagem de sucesso na sessão (Flash Attribute) e redirecionamos para `/login`, onde ela é consumida e removida. No logout, chamamos `session.invalidate()` e redirecionamos para `/login?logout=true` em vez de gravar na sessão, justamente para não recriar uma sessão vazia logo após destruir a anterior."*

**Trecho no Código:** `LogoutServlet.java`
```java
private void encerrarSessao(HttpServletRequest request, HttpServletResponse response) throws IOException {
    HttpSession session = request.getSession(false);
    if (session != null) {
        session.invalidate();
    }
    // PRG sem recriar uma nova sessão vazia logo após o invalidate()
    response.sendRedirect(request.getContextPath() + "/login?logout=true");
}
```

---

### Pergunta 6: *"Quais cuidados extras de segurança vocês aplicaram além do login?"*
> **Resposta:**  
> - **SQL Injection:** Todas as consultas em `UsuarioDAO` usam `PreparedStatement` com parâmetros posicionais (`?`), sem concatenação de Strings.  
> - **XSS e Scriptlets:** Zero scriptlets (`<% ... %>`) nas JSPs; os valores exibidos passam por `<c:out>` (escape automático de HTML) e todas as telas ficam protegidas em `/WEB-INF/views/`.  
> - **Session Fixation:** No `LoginServlet`, chamamos `request.changeSessionId()` após autenticar — troca o ID da sessão mantendo um eventual carrinho já montado antes do login.  
> - **Enumeração de usuários:** E-mail inexistente e senha incorreta retornam exatamente a mesma mensagem (`"E-mail ou senha inválidos."`).  
> - **Botão Voltar após Logout:** O `AuthenticationFilter` envia `Cache-Control: no-cache, no-store, must-revalidate` em rotas privadas.  
> - **Open Redirect:** O `LoginServlet` valida `isDestinoInternoSeguro(urlDestino)` (começa com `/`, não começa com `//`, sem quebras de linha) antes de redirecionar após o login.

---

### Pergunta 7: *"Como você testou esse módulo sem precisar subir o Tomcat ou conectar no MySQL?"*
> **Resposta:**  
> *"Criamos **14 testes unitários com JUnit 5** em 3 classes: `UsuarioServiceTest` (8 testes), `AuthenticationFilterTest` (4 testes) e `SessionListenerTest` (2 testes). Para isolar do banco, injetamos um `InMemoryUsuarioDAO` pelo construtor do `UsuarioService`. Para testar o filtro e o listener sem Tomcat, usamos `java.lang.reflect.Proxy` simulando `HttpServletRequest`, `HttpServletResponse`, `HttpSession` e `ServletContext` em memória — tudo executado automaticamente no CI do GitHub Actions."*

---

## 💡 5. Dicas Rápidas para a Apresentação

1. **Foque no papel de cada camada:** Filter protege rotas, Servlet trata HTTP/PRG, Service aplica regras e BCrypt, DAO isola o SQL.
2. **Deixe o console do Tomcat visível:** ao logar e sair durante a demo, os logs do `SessionListener` e do `AuthenticationFilter` aparecem ao vivo, comprovando o funcionamento de `@WebListener` e `@WebFilter`.
3. **Integração com os outros módulos:** destaque que o `changeSessionId()` no login preserva o `SessionAttributes.CARRINHO` (Módulo 3) para o cliente finalizar o pedido no Checkout ACID (Módulo 4).

---

## 📁 6. Resumo dos Arquivos Entregues no Módulo 2

| Camada | Arquivo | Responsabilidade |
| :--- | :--- | :--- |
| **Banco** | `database.sql` | Tabela `usuario` (`email UNIQUE`, `papel ENUM`) e seeds com hash BCrypt |
| **Config** | `SessionAttributes.java` | Constantes centralizadas de atributos da `HttpSession` e `ServletContext` |
| **Model** | `Usuario.java`, `PapelUsuario.java` | Entidade `Serializable` com `isAdmin()` e `semSenha()`, e enum `CLIENTE`/`ADMIN` |
| **Persistência** | `UsuarioDAO.java` | Consultas com `PreparedStatement`, `HikariCP`, `RETURN_GENERATED_KEYS` e `DataAccessException` |
| **Negócio** | `UsuarioService.java` | Validações, e-mail único, hash/verificação BCrypt, perfis e `RegraNegocioException` |
| **Controle** | `LoginServlet.java`, `CadastroServlet.java`, `LogoutServlet.java` | Rotas `/login`, `/cadastro` e `/logout` com PRG, Flash Attributes e `changeSessionId()` |
| **Segurança** | `AuthenticationFilter.java` | `@WebFilter` protegendo rotas privadas, `403` em `/admin/*` e headers anti-cache |
| **Listeners** | `SessionListener.java`, `AppContextListener.java` | `@WebListener` para contagem de sessões, auditoria de login/logout e fechamento do HikariCP |
| **Apresentação** | `login.jsp`, `cadastro.jsp`, `acesso-negado.jsp`, `navbar.jsp` | Telas em `/WEB-INF/views/` com JSTL (`<c:if>`, `<c:choose>`, `<c:out>`) e EL, zero scriptlets |
| **Testes** | `UsuarioServiceTest.java`, `AuthenticationFilterTest.java`, `SessionListenerTest.java` | 14 testes unitários com JUnit 5 (sem depender de MySQL ou Tomcat) |
