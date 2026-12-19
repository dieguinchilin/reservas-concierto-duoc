const API = "https://i6k6rn2mxd.execute-api.us-east-1.amazonaws.com/api/bff";

const scope = "https://dieguin.onmicrosoft.com/8e66f847-180f-4c4e-ab3c-df7f6139c820/access_as_user";

const msalConfig = {
    auth: {
        clientId: "47090fd0-3ecc-4b50-9eda-875e064329c6",
        authority: "https://dieguin.b2clogin.com/dieguin.onmicrosoft.com/B2C_1_reservas_login",
        knownAuthorities: ["dieguin.b2clogin.com"],
        redirectUri: "http://localhost:5501/index.html"
    },
    cache: {
        cacheLocation: "sessionStorage"
    }
};

const $ = id => document.getElementById(id);

let auth;
let cuenta = null;
let eventos = [];

function mostrar(datos) {
    $("resultado").textContent =
        typeof datos === "string"
            ? datos
            : JSON.stringify(datos, null, 2);
}

function moneda(valor) {
    return Number(valor).toLocaleString("es-CL", {
        style: "currency",
        currency: "CLP"
    });
}

function actualizarUsuario() {
    const conectado = Boolean(cuenta);

    $("btnLogin").hidden = conectado;
    $("btnLogout").hidden = !conectado;

    if (!conectado) return;

    const claims = cuenta.idTokenClaims || {};
    const correo = claims.emails?.[0] ||
        claims.email || cuenta.username;

    $("usuario").textContent = "Sesión iniciada: " + correo;
    $("nombreCliente").value = cuenta.name || "";
    $("correoCliente").value = correo || "";
    $("correoCliente").readOnly = true;

    const admin =
        (claims.oid || claims.sub) ===
        "3fd3877e-2113-4e26-aada-f74c5eb49086";

    $("administracion").hidden = !admin;
}

async function iniciarSesion() {
    await auth.loginRedirect({
        scopes: ["openid", scope]
    });
}

async function cerrarSesion() {
    await auth.logoutRedirect({
        account: cuenta,
        postLogoutRedirectUri: "http://localhost:5501/index.html"
    });
}

async function obtenerToken() {
    if (!cuenta) {
        throw new Error("Primero debes iniciar sesión.");
    }

    try {
        const respuesta = await auth.acquireTokenSilent({
            scopes: [scope],
            account: cuenta
        });

        return respuesta.accessToken;
    } catch (error) {
        if (error instanceof msal.InteractionRequiredAuthError) {
            await auth.acquireTokenRedirect({
                scopes: [scope],
                account: cuenta
            });
        }
        throw error;
    }
}

async function peticion(ruta, metodo = "GET", datos = null) {
    const token = await obtenerToken();

    const opciones = {
        method: metodo,
        headers: {
            Authorization: "Bearer " + token
        }
    };

    if (datos !== null) {
        opciones.headers["Content-Type"] = "application/json";
        opciones.body = JSON.stringify(datos);
    }

    const respuesta = await fetch(API + ruta, opciones);
    const texto = await respuesta.text();

    let contenido;

    try {
        contenido = JSON.parse(texto);
    } catch {
        contenido = texto;
    }

    mostrar({
        estadoHTTP: respuesta.status,
        respuesta: contenido
    });

    if (!respuesta.ok) {
        throw new Error("Error HTTP " + respuesta.status);
    }

    return contenido;
}

async function cargarEventos() {
    const datos = await peticion("/eventos");

    eventos = Array.isArray(datos) ? datos : [];

    $("eventos").replaceChildren();
    $("eventoId").replaceChildren();

    eventos.filter(e => e.disponible).forEach(evento => {
        const tarjeta = document.createElement("div");
        tarjeta.className = "evento";

        const titulo = document.createElement("h3");
        titulo.textContent = evento.nombre;

        const fecha = document.createElement("p");
        fecha.textContent = "Fecha: " + evento.fecha;

        const precio = document.createElement("p");
        precio.textContent = "Precio: " + moneda(evento.precio);

        tarjeta.append(titulo, fecha, precio);
        $("eventos").appendChild(tarjeta);

        const opcion = document.createElement("option");
        opcion.value = evento.id;
        opcion.textContent = evento.nombre;

        $("eventoId").appendChild(opcion);
    });
}

function datosCompra() {
    const eventoId = Number($("eventoId").value);
    const cantidadEntradas = Number($("cantidadEntradas").value);

    if (!eventoId || !Number.isInteger(cantidadEntradas) ||
        cantidadEntradas < 1) {
        throw new Error("Selecciona un evento y una cantidad válida.");
    }

    return {
        eventoId,
        nombreCliente: $("nombreCliente").value.trim(),
        correoCliente: $("correoCliente").value.trim(),
        cantidadEntradas
    };
}

function verResumen() {
    const datos = datosCompra();

    const evento = eventos.find(
        e => Number(e.id) === datos.eventoId
    );

    if (!evento) {
        throw new Error("Evento no encontrado.");
    }

    $("resumen").textContent =
        evento.nombre +
        " | Entradas: " + datos.cantidadEntradas +
        " | Precio unitario: " + moneda(evento.precio) +
        " | Total: " +
        moneda(evento.precio * datos.cantidadEntradas);
}

async function comprar() {
    const datos = datosCompra();

    if (!datos.nombreCliente || !datos.correoCliente) {
        throw new Error("Completa los datos del cliente.");
    }

    const resultado = await peticion(
        "/compras/confirmar", "POST", datos
    );

    $("resultadoCompra").textContent =
        "Compra registrada. " +
        "Reserva: " + (resultado.reservaId || resultado.id || "") +
        " | Estado: " + (resultado.estado || "");
}

async function crearEvento() {
    const datos = {
        nombre: $("nombreEvento").value.trim(),
        fecha: $("fechaEvento").value,
        precio: Number($("precioEvento").value),
        disponible: true
    };

    if (!datos.nombre || !datos.fecha || datos.precio <= 0) {
        throw new Error("Completa correctamente el evento.");
    }

    if (datos.fecha.length === 16) {
        datos.fecha += ":00";
    }

    await peticion("/eventos", "POST", datos);
    await cargarEventos();
}

async function consumirTicket() {
    await peticion("/tickets/consumir", "POST");
}

function ejecutar(funcion) {
    return async function () {
        try {
            await funcion();
        } catch (error) {
            mostrar("Error: " + error.message);
        }
    };
}

async function iniciar() {
    auth = new msal.PublicClientApplication(msalConfig);

    const respuesta = await auth.handleRedirectPromise();

    cuenta = respuesta?.account ||
        auth.getAllAccounts()[0] || null;

    actualizarUsuario();

    $("btnLogin").onclick = ejecutar(iniciarSesion);
    $("btnLogout").onclick = ejecutar(cerrarSesion);
    $("btnEventos").onclick = ejecutar(cargarEventos);
    $("btnResumen").onclick = ejecutar(verResumen);
    $("btnComprar").onclick = ejecutar(comprar);
    $("btnCrearEvento").onclick = ejecutar(crearEvento);
    $("btnConsumir").onclick = ejecutar(consumirTicket);

    if (cuenta) {
        await ejecutar(cargarEventos)();
    }
}

iniciar().catch(error => mostrar(error.message));
