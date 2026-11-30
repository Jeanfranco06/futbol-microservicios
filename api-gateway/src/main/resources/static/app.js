const state = {
    equipos: [],
    encuentros: [],
    tabla: [],
    configPuntaje: { puntosVictoria: 3, puntosEmpate: 1, puntosDerrota: 0 },
    serviciosInfo: {}
};

const ESCUDOS_MAP = [
    { key: 'real madrid', src: '/img/escudos/real-madrid.svg' },
    { key: 'barcelona', src: '/img/escudos/fc-barcelona.svg' },
    { key: 'atletico', src: '/img/escudos/atletico-madrid.svg' },
    { key: 'arsenal', src: '/img/escudos/arsenal.svg' },
    { key: 'bayern', src: '/img/escudos/bayern-munich.svg' },
    { key: 'dortmund', src: '/img/escudos/dortmund.svg' },
    { key: 'inter', src: '/img/escudos/inter-milan.svg' },
    { key: 'liverpool', src: '/img/escudos/liverpool.svg' },
    { key: 'manchester city', src: '/img/escudos/manchester-city.svg' },
    { key: 'psg', src: '/img/escudos/psg.svg' },
    { key: 'paris', src: '/img/escudos/psg.svg' }
];

document.addEventListener('DOMContentLoaded', async () => {
    document.getElementById('enc-fecha').value = new Date().toISOString().split('T')[0];

    document.getElementById('form-encuentro').addEventListener('submit', guardarEncuentro);
    document.getElementById('form-equipo').addEventListener('submit', guardarEquipo);

    await recargarTodo();
});

async function fetchJSON(url, options = {}) {
    const resp = await fetch(url, options);
    if (!resp.ok) {
        let mensaje = `Error HTTP ${resp.status}`;
        try {
            const err = await resp.json();
            mensaje = err.error || err.message || mensaje;
        } catch {}
        throw new Error(mensaje);
    }
    if (resp.status === 204) return null;
    return resp.json();
}

async function recargarTodo() {
    try {
        const [equipos, encuentros, tabla, configPuntaje] = await Promise.all([
            fetchJSON('/api/equipos'),
            fetchJSON('/api/encuentros'),
            fetchJSON('/api/estadisticas/tabla-posiciones'),
            fetchJSON('/api/estadisticas/configuracion').catch(() => ({ puntosVictoria: 3, puntosEmpate: 1, puntosDerrota: 0 }))
        ]);

        state.equipos = equipos || [];
        state.encuentros = encuentros || [];
        state.tabla = tabla || [];
        state.configPuntaje = configPuntaje;

        renderizarKPIsYHero();
        renderizarTiraClubes();
        renderizarTablas();
        renderizarPartidosHome();
        poblarSelectsEquipos();
        filtrarEncuentros();
        renderizarClubesGrid();
        cargarEstadoMicroservicios();
    } catch (err) {
        mostrarToast(err.message || 'No se pudo conectar con los microservicios', 'error');
    }
}

async function cargarEstadoMicroservicios() {
    const servicios = [
        { id: 'equipo-service', rol: 'MS 2 · Gestión de Equipos', url: '/api/equipos/info', icono: 'fa-shield-halved' },
        { id: 'encuentro-service', rol: 'MS 1 · Registro de Resultados', url: '/api/encuentros/info', icono: 'fa-futbol' },
        { id: 'estadistica-service', rol: 'MS 3 · Tabla y Estadísticas', url: '/api/estadisticas/info', icono: 'fa-chart-line' }
    ];

    const resultados = await Promise.all(servicios.map(async s => {
        try {
            const info = await fetchJSON(s.url);
            return { ...s, online: true, info };
        } catch {
            return { ...s, online: false, info: null };
        }
    }));

    const grid = document.getElementById('microservicios-status-grid');
    grid.innerHTML = resultados.map(s => `
        <div class="liga-card p-4 flex items-center justify-between gap-3">
            <div class="flex items-center gap-3">
                <div class="w-10 h-10 rounded-lg ${s.online ? 'bg-green-100 text-green-800' : 'bg-rose-100 text-rose-700'} flex items-center justify-center">
                    <i class="fa-solid ${s.icono}"></i>
                </div>
                <div>
                    <div class="font-bold text-sm text-slate-900">${esc(s.id)}</div>
                    <div class="text-xs text-slate-500">${esc(s.rol)}</div>
                    ${s.online
                        ? `<div class="text-[11px] font-mono text-green-800 mt-0.5">${esc(s.info.instanceIp)}:${esc(s.info.port)} · ${esc(s.info.hostname)}</div>`
                        : `<div class="text-[11px] text-rose-600 mt-0.5">Sin respuesta vía Gateway</div>`}
                </div>
            </div>
            <span class="px-2.5 py-1 rounded-full text-[11px] font-bold ${s.online ? 'bg-green-100 text-green-800' : 'bg-rose-100 text-rose-700'}">
                ${s.online ? 'ONLINE' : 'OFFLINE'}
            </span>
        </div>
    `).join('');
}

function cambiarVista(vista) {
    document.querySelectorAll('.vista-panel').forEach(sec => sec.classList.add('hidden'));
    const destino = document.getElementById(`vista-${vista}`);
    if (destino) destino.classList.remove('hidden');

    document.querySelectorAll('.nav-tab').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.vista === vista);
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function renderizarKPIsYHero() {
    const totalPartidos = state.encuentros.length;
    const totalGoles = state.encuentros.reduce((acc, e) => acc + (e.golesLocal || 0) + (e.golesVisitante || 0), 0);
    const promedio = totalPartidos > 0 ? (totalGoles / totalPartidos).toFixed(2) : '0.00';

    document.getElementById('kpi-clubes').textContent = state.equipos.length;
    document.getElementById('kpi-partidos').textContent = totalPartidos;
    document.getElementById('kpi-goles').textContent = totalGoles;
    document.getElementById('kpi-promedio').textContent = promedio;

    const cfg = state.configPuntaje;
    document.getElementById('badge-puntaje-config').textContent =
        `${cfg.puntosVictoria} pts victoria · ${cfg.puntosEmpate} empate · ${cfg.puntosDerrota} derrota`;

    const heroBox = document.getElementById('hero-partido-destacado');
    const ultimo = [...state.encuentros].sort((a, b) => (b.id || 0) - (a.id || 0))[0];

    if (!ultimo) {
        heroBox.innerHTML = `
            <div class="text-center py-6 space-y-2">
                <p class="text-sm font-semibold text-slate-600">Aún no hay encuentros registrados.</p>
                <button type="button" onclick="cambiarVista('encuentros')" class="liga-btn-primary text-xs font-bold px-4 py-2 rounded-lg">
                    Registrar primer resultado
                </button>
            </div>`;
        return;
    }

    heroBox.innerHTML = `
        <div class="flex items-center justify-between text-xs font-bold uppercase text-green-800 mb-3">
            <span>Último Resultado · Jornada ${ultimo.jornada || 1}</span>
            <span class="text-slate-500 font-semibold">${esc(ultimo.fecha || '')}</span>
        </div>
        <div class="flex items-center justify-between gap-3 py-3">
            <div class="flex-1 flex flex-col items-center text-center gap-2 cursor-pointer" onclick="abrirPerfilClub(${ultimo.equipoLocalId})">
                ${avatarEscudo(ultimo.equipoLocalNombre, 'w-12 h-12')}
                <span class="font-bold text-sm text-slate-900 leading-tight">${esc(ultimo.equipoLocalNombre)}</span>
            </div>
            <div class="px-4 py-2 rounded-lg bg-slate-100 border border-slate-200 text-center">
                <span class="font-extrabold text-2xl text-slate-900">${ultimo.golesLocal} - ${ultimo.golesVisitante}</span>
            </div>
            <div class="flex-1 flex flex-col items-center text-center gap-2 cursor-pointer" onclick="abrirPerfilClub(${ultimo.equipoVisitanteId})">
                ${avatarEscudo(ultimo.equipoVisitanteNombre, 'w-12 h-12')}
                <span class="font-bold text-sm text-slate-900 leading-tight">${esc(ultimo.equipoVisitanteNombre)}</span>
            </div>
        </div>
        <div class="mt-3 pt-3 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
            <span><i class="fa-solid fa-location-dot text-green-700 mr-1"></i>${esc(ultimo.estadio || 'Estadio oficial')}</span>
            <span class="font-semibold text-green-700">${esc(ultimo.estado || 'FINALIZADO')}</span>
        </div>
    `;
}

function renderizarTiraClubes() {
    const strip = document.getElementById('home-strip-clubes');
    if (state.equipos.length === 0) {
        strip.innerHTML = '<span class="text-xs text-slate-400">Sin clubes registrados todavía</span>';
        return;
    }
    strip.innerHTML = state.equipos.map(eq => `
        <button type="button" onclick="abrirPerfilClub(${eq.id})" title="${esc(eq.nombre)}"
                class="flex items-center gap-2 px-2.5 py-1.5 rounded-lg hover:bg-slate-100 transition">
            ${avatarEscudo(eq.nombre, 'w-7 h-7')}
            <span class="text-xs font-semibold text-slate-700 hidden sm:inline">${esc(eq.nombre)}</span>
        </button>
    `).join('');
}

function renderizarTablas() {
    const filasHTML = construirFilasTabla(state.tabla);
    document.getElementById('home-tabla-body').innerHTML = filasHTML;
    document.getElementById('posiciones-tabla-body').innerHTML = filasHTML;
}

function construirFilasTabla(tabla) {
    if (!tabla || tabla.length === 0) {
        return `<tr><td colspan="10" class="py-8 text-center text-slate-400">No hay posiciones calculadas aún. Registra un encuentro o presiona Recalcular.</td></tr>`;
    }
    const total = tabla.length;
    return tabla.map((p, idx) => {
        let zona = 'zona-NORMAL';
        if (idx === 0) zona = 'zona-CAMPEON';
        else if (idx < Math.min(4, total - 1)) zona = 'zona-CLASIFICACION';
        else if (total >= 4 && idx === total - 1) zona = 'zona-DESCENSO';

        const difColor = p.diferenciaGoles > 0 ? 'text-green-700 font-semibold'
            : p.diferenciaGoles < 0 ? 'text-rose-600 font-semibold' : 'text-slate-500';
        const difTxt = p.diferenciaGoles > 0 ? `+${p.diferenciaGoles}` : `${p.diferenciaGoles}`;

        return `
            <tr class="hover:bg-slate-50 transition ${zona}">
                <td class="py-3 px-2 text-left font-bold text-slate-700">${p.posicion}</td>
                <td class="py-3 px-3 text-left">
                    <button type="button" onclick="abrirPerfilClub(${p.equipoId})" class="flex items-center gap-2.5 hover:text-green-800 transition text-left">
                        ${avatarEscudo(p.nombreEquipo, 'w-6 h-6')}
                        <span class="font-bold text-slate-900">${esc(p.nombreEquipo)}</span>
                    </button>
                </td>
                <td class="py-3 px-2 font-medium">${p.partidosJugados}</td>
                <td class="py-3 px-2 text-slate-600">${p.ganados}</td>
                <td class="py-3 px-2 text-slate-600">${p.empatados}</td>
                <td class="py-3 px-2 text-slate-600">${p.perdidos}</td>
                <td class="py-3 px-2 text-slate-600">${p.golesFavor}</td>
                <td class="py-3 px-2 text-slate-600">${p.golesContra}</td>
                <td class="py-3 px-2 ${difColor}">${difTxt}</td>
                <td class="py-3 px-3 text-right font-extrabold text-base text-green-900">${p.puntos}</td>
            </tr>
        `;
    }).join('');
}

function renderizarPartidosHome() {
    const cont = document.getElementById('home-partidos-lista');
    const recientes = [...state.encuentros].sort((a, b) => (b.id || 0) - (a.id || 0)).slice(0, 6);
    if (recientes.length === 0) {
        cont.innerHTML = '<div class="liga-card p-6 text-center text-sm text-slate-400 md:col-span-2">No hay encuentros registrados.</div>';
        return;
    }
    cont.innerHTML = recientes.map(e => `
        <div class="liga-card p-4 space-y-2">
            <div class="flex items-center justify-between text-xs text-slate-500">
                <span class="font-bold text-green-800 uppercase">Jornada ${e.jornada || 1}</span>
                <span>${esc(e.fecha || '')}</span>
            </div>
            <div class="flex items-center justify-between gap-2 py-1">
                <div class="flex-1 flex items-center gap-2">
                    ${avatarEscudo(e.equipoLocalNombre, 'w-7 h-7')}
                    <span class="font-bold text-sm text-slate-900">${esc(e.equipoLocalNombre)}</span>
                </div>
                <div class="px-3 py-1 rounded-md bg-green-900 text-white font-extrabold text-sm">
                    ${e.golesLocal} - ${e.golesVisitante}
                </div>
                <div class="flex-1 flex items-center justify-end gap-2">
                    <span class="font-bold text-sm text-slate-900 text-right">${esc(e.equipoVisitanteNombre)}</span>
                    ${avatarEscudo(e.equipoVisitanteNombre, 'w-7 h-7')}
                </div>
            </div>
            <div class="text-[11px] text-slate-400 flex items-center justify-between pt-1 border-t border-slate-100">
                <span><i class="fa-solid fa-location-dot text-green-700 mr-1"></i>${esc(e.estadio || 'Estadio oficial')}</span>
                <span>ID #${e.id}</span>
            </div>
        </div>
    `).join('');
}

function poblarSelectsEquipos() {
    const opts = state.equipos.map(e => `<option value="${e.id}">${esc(e.nombre)}</option>`).join('');
    const selLocal = document.getElementById('enc-local');
    const selVis = document.getElementById('enc-visitante');
    const prevLocal = selLocal.value;
    const prevVis = selVis.value;

    selLocal.innerHTML = opts || '<option value="">Registra clubes primero</option>';
    selVis.innerHTML = opts || '<option value="">Registra clubes primero</option>';

    if (prevLocal && state.equipos.some(e => String(e.id) === prevLocal)) selLocal.value = prevLocal;
    if (prevVis && state.equipos.some(e => String(e.id) === prevVis)) selVis.value = prevVis;
    else if (state.equipos.length > 1) selVis.selectedIndex = 1;

    const filtro = document.getElementById('filtro-enc-equipo');
    const prevFiltro = filtro.value;
    filtro.innerHTML = '<option value="">Todos los clubes</option>' + opts;
    if (prevFiltro) filtro.value = prevFiltro;
}

function filtrarEncuentros() {
    const equipoId = document.getElementById('filtro-enc-equipo').value;
    const jornada = document.getElementById('filtro-enc-jornada').value;

    let lista = [...state.encuentros].sort((a, b) => (b.id || 0) - (a.id || 0));
    if (equipoId) {
        lista = lista.filter(e => String(e.equipoLocalId) === equipoId || String(e.equipoVisitanteId) === equipoId);
    }
    if (jornada) {
        lista = lista.filter(e => String(e.jornada) === String(jornada));
    }

    const cont = document.getElementById('lista-encuentros-completa');
    if (lista.length === 0) {
        cont.innerHTML = '<p class="text-sm text-slate-400 text-center py-6">No hay encuentros que coincidan con el filtro.</p>';
        return;
    }

    cont.innerHTML = lista.map(e => `
        <div class="py-3.5 flex flex-wrap items-center justify-between gap-3">
            <div class="flex items-center gap-3 min-w-[260px] flex-1">
                <span class="text-xs font-bold bg-green-50 text-green-800 border border-green-200 px-2 py-1 rounded">J${e.jornada || 1}</span>
                <div class="flex items-center gap-2 font-bold text-sm text-slate-900">
                    ${avatarEscudo(e.equipoLocalNombre, 'w-6 h-6')}
                    <span>${esc(e.equipoLocalNombre)}</span>
                </div>
                <span class="px-2.5 py-0.5 rounded bg-slate-900 text-white font-extrabold text-sm">${e.golesLocal} - ${e.golesVisitante}</span>
                <div class="flex items-center gap-2 font-bold text-sm text-slate-900">
                    <span>${esc(e.equipoVisitanteNombre)}</span>
                    ${avatarEscudo(e.equipoVisitanteNombre, 'w-6 h-6')}
                </div>
            </div>
            <div class="flex items-center gap-3 text-xs text-slate-500">
                <span>${esc(e.fecha || '')}</span>
                <span class="hidden sm:inline">· ${esc(e.estadio || '')}</span>
                <button type="button" onclick="editarEncuentro(${e.id})" class="px-2.5 py-1 rounded border border-slate-300 hover:bg-slate-100 text-slate-700 font-semibold">
                    <i class="fa-solid fa-pen"></i>
                </button>
                <button type="button" onclick="eliminarEncuentro(${e.id})" class="px-2.5 py-1 rounded border border-rose-200 hover:bg-rose-50 text-rose-600 font-semibold">
                    <i class="fa-solid fa-trash"></i>
                </button>
            </div>
        </div>
    `).join('');
}

async function guardarEncuentro(ev) {
    ev.preventDefault();
    const id = document.getElementById('enc-id').value;
    const payload = {
        jornada: Number(document.getElementById('enc-jornada').value),
        equipoLocalId: Number(document.getElementById('enc-local').value),
        equipoVisitanteId: Number(document.getElementById('enc-visitante').value),
        golesLocal: Number(document.getElementById('enc-goles-local').value),
        golesVisitante: Number(document.getElementById('enc-goles-visitante').value),
        fecha: document.getElementById('enc-fecha').value,
        estadio: document.getElementById('enc-estadio').value.trim() || null
    };

    try {
        if (id) {
            await fetchJSON(`/api/encuentros/${id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            mostrarToast('Encuentro actualizado y tabla recalculada vía Eureka', 'success');
            cancelarEdicionEncuentro();
        } else {
            const creado = await fetchJSON('/api/encuentros', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            const extra = creado.estadisticaNotificada ? ' y tabla actualizada en estadistica-service' : '';
            mostrarToast(`Resultado registrado: ${creado.equipoLocalNombre} ${creado.golesLocal}-${creado.golesVisitante} ${creado.equipoVisitanteNombre}${extra}`, 'success');
            document.getElementById('enc-goles-local').value = 0;
            document.getElementById('enc-goles-visitante').value = 0;
            document.getElementById('enc-estadio').value = '';
        }
        await recargarTodo();
    } catch (err) {
        mostrarToast(err.message, 'error');
    }
}

function editarEncuentro(id) {
    const e = state.encuentros.find(x => x.id === id);
    if (!e) return;
    document.getElementById('enc-id').value = e.id;
    document.getElementById('enc-local').value = e.equipoLocalId;
    document.getElementById('enc-visitante').value = e.equipoVisitanteId;
    document.getElementById('enc-goles-local').value = e.golesLocal;
    document.getElementById('enc-goles-visitante').value = e.golesVisitante;
    document.getElementById('enc-jornada').value = e.jornada || 1;
    document.getElementById('enc-fecha').value = e.fecha || new Date().toISOString().split('T')[0];
    document.getElementById('enc-estadio').value = e.estadio || '';
    document.getElementById('form-encuentro-titulo').textContent = `Editando Encuentro #${e.id}`;
    document.getElementById('btn-guardar-encuentro-texto').textContent = 'Actualizar Resultado';
    document.getElementById('btn-cancelar-edicion-encuentro').classList.remove('hidden');
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function cancelarEdicionEncuentro() {
    document.getElementById('enc-id').value = '';
    document.getElementById('enc-goles-local').value = 0;
    document.getElementById('enc-goles-visitante').value = 0;
    document.getElementById('enc-estadio').value = '';
    document.getElementById('form-encuentro-titulo').textContent = 'Registrar Nuevo Resultado';
    document.getElementById('btn-guardar-encuentro-texto').textContent = 'Guardar Resultado';
    document.getElementById('btn-cancelar-edicion-encuentro').classList.add('hidden');
}

async function eliminarEncuentro(id) {
    if (!confirm(`¿Eliminar el encuentro #${id}? Se recalculará la tabla de posiciones.`)) return;
    try {
        await fetchJSON(`/api/encuentros/${id}`, { method: 'DELETE' });
        mostrarToast('Encuentro eliminado y tabla recalculada', 'success');
        await recargarTodo();
    } catch (err) {
        mostrarToast(err.message, 'error');
    }
}

function renderizarClubesGrid() {
    const grid = document.getElementById('clubes-grid');
    if (state.equipos.length === 0) {
        grid.innerHTML = '<div class="liga-card p-6 text-center text-sm text-slate-400 sm:col-span-2 lg:col-span-3">No hay clubes registrados todavía.</div>';
        return;
    }
    grid.innerHTML = state.equipos.map(eq => `
        <div class="liga-card p-5 flex flex-col justify-between gap-4 hover:border-green-600 transition">
            <div class="flex items-center gap-3.5 cursor-pointer" onclick="abrirPerfilClub(${eq.id})">
                ${avatarEscudo(eq.nombre, 'w-12 h-12')}
                <div>
                    <h4 class="font-extrabold text-base text-slate-900">${esc(eq.nombre)}</h4>
                    <p class="text-xs text-slate-500"><i class="fa-solid fa-location-dot text-green-700 mr-1"></i>${esc(eq.estadio || 'Sin estadio')} · ${esc(eq.ciudad || 'Sin ciudad')}</p>
                    <p class="text-xs text-slate-400 mt-0.5">DT: ${esc(eq.directorTecnico || 'Por definir')}</p>
                </div>
            </div>
            <div class="pt-3 border-t border-slate-100 flex items-center justify-between gap-2">
                <button type="button" onclick="abrirPerfilClub(${eq.id})" class="text-xs font-bold text-green-800 hover:underline">
                    Ver perfil y estadísticas <i class="fa-solid fa-arrow-right ml-1"></i>
                </button>
                <div class="flex gap-1.5">
                    <button type="button" onclick="editarEquipo(${eq.id})" class="px-2 py-1 text-xs rounded border border-slate-300 hover:bg-slate-100 text-slate-700">
                        <i class="fa-solid fa-pen"></i>
                    </button>
                    <button type="button" onclick="eliminarEquipo(${eq.id})" class="px-2 py-1 text-xs rounded border border-rose-200 hover:bg-rose-50 text-rose-600">
                        <i class="fa-solid fa-trash"></i>
                    </button>
                </div>
            </div>
        </div>
    `).join('');
}

async function guardarEquipo(ev) {
    ev.preventDefault();
    const id = document.getElementById('eq-id').value;
    const payload = {
        nombre: document.getElementById('eq-nombre').value.trim(),
        estadio: document.getElementById('eq-estadio').value.trim(),
        ciudad: document.getElementById('eq-ciudad').value.trim(),
        directorTecnico: document.getElementById('eq-dt').value.trim()
    };

    try {
        if (id) {
            await fetchJSON(`/api/equipos/${id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            mostrarToast('Club actualizado correctamente', 'success');
            cancelarEdicionEquipo();
        } else {
            await fetchJSON('/api/equipos', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            mostrarToast(`Club "${payload.nombre}" registrado en equipo-service`, 'success');
            document.getElementById('form-equipo').reset();
        }
        await recargarTodo();
    } catch (err) {
        mostrarToast(err.message, 'error');
    }
}

function editarEquipo(id) {
    const eq = state.equipos.find(e => e.id === id);
    if (!eq) return;
    document.getElementById('eq-id').value = eq.id;
    document.getElementById('eq-nombre').value = eq.nombre || '';
    document.getElementById('eq-estadio').value = eq.estadio || '';
    document.getElementById('eq-ciudad').value = eq.ciudad || '';
    document.getElementById('eq-dt').value = eq.directorTecnico || '';
    document.getElementById('form-equipo-titulo').textContent = `Editando Club: ${eq.nombre}`;
    document.getElementById('btn-guardar-equipo-texto').textContent = 'Actualizar';
    document.getElementById('btn-cancelar-edicion-equipo').classList.remove('hidden');
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function cancelarEdicionEquipo() {
    document.getElementById('eq-id').value = '';
    document.getElementById('form-equipo').reset();
    document.getElementById('form-equipo-titulo').textContent = 'Registrar Nuevo Club';
    document.getElementById('btn-guardar-equipo-texto').textContent = 'Guardar Club';
    document.getElementById('btn-cancelar-edicion-equipo').classList.add('hidden');
}

async function eliminarEquipo(id) {
    if (!confirm('¿Eliminar este club?')) return;
    try {
        await fetchJSON(`/api/equipos/${id}`, { method: 'DELETE' });
        mostrarToast('Club eliminado', 'success');
        await recargarTodo();
    } catch (err) {
        mostrarToast(err.message, 'error');
    }
}

async function abrirPerfilClub(id) {
    const modal = document.getElementById('modal-perfil-club');
    const body = document.getElementById('modal-perfil-body');
    body.innerHTML = '<p class="text-sm text-slate-500 text-center py-6">Consultando equipo-service → estadistica-service vía Eureka...</p>';
    modal.classList.remove('hidden');
    modal.classList.add('flex');

    try {
        const perfil = await fetchJSON(`/api/equipos/${id}/perfil`);
        const eq = perfil.equipo;
        const st = perfil.estadistica;
        body.innerHTML = `
            <div class="flex items-center gap-4">
                ${avatarEscudo(eq.nombre, 'w-16 h-16')}
                <div>
                    <h4 class="font-extrabold text-xl text-slate-900">${esc(eq.nombre)}</h4>
                    <p class="text-xs text-slate-500">${esc(eq.estadio || 'Estadio por definir')} · ${esc(eq.ciudad || '')}</p>
                    <p class="text-xs text-slate-500">DT: ${esc(eq.directorTecnico || 'Por definir')}</p>
                </div>
            </div>
            <div class="grid grid-cols-4 gap-3 text-center">
                <div class="bg-slate-50 border border-slate-200 rounded-lg p-3">
                    <div class="text-xs text-slate-500 font-semibold">PJ</div>
                    <div class="text-xl font-extrabold text-slate-900">${st.partidosJugados}</div>
                </div>
                <div class="bg-green-50 border border-green-200 rounded-lg p-3">
                    <div class="text-xs text-green-800 font-semibold">PG / PE / PP</div>
                    <div class="text-base font-extrabold text-green-900">${st.ganados}-${st.empatados}-${st.perdidos}</div>
                </div>
                <div class="bg-slate-50 border border-slate-200 rounded-lg p-3">
                    <div class="text-xs text-slate-500 font-semibold">Goles</div>
                    <div class="text-base font-extrabold text-slate-900">${st.golesFavor}:${st.golesContra}</div>
                </div>
                <div class="bg-green-900 text-white rounded-lg p-3">
                    <div class="text-xs text-green-200 font-semibold">PTOS</div>
                    <div class="text-xl font-extrabold">${st.puntos}</div>
                </div>
            </div>
            <div class="text-xs bg-green-50 border border-green-200 text-green-900 rounded-lg px-3 py-2 flex items-center justify-between">
                <span><i class="fa-solid fa-link mr-1.5"></i>Comunicación inter-servicio:</span>
                <span class="font-bold">${esc(perfil.origenEstadistica)}</span>
            </div>
        `;
    } catch (err) {
        body.innerHTML = `<p class="text-sm text-rose-600 text-center py-6">${esc(err.message)}</p>`;
    }
}

function cerrarModalPerfil() {
    const modal = document.getElementById('modal-perfil-club');
    modal.classList.add('hidden');
    modal.classList.remove('flex');
}

async function recalcularTabla() {
    try {
        await fetchJSON('/api/estadisticas/recalcular', { method: 'POST' });
        mostrarToast('Tabla de posiciones recalculada desde equipo-service y encuentro-service', 'success');
        await recargarTodo();
    } catch (err) {
        mostrarToast(err.message, 'error');
    }
}

function exportarTablaCSV() {
    if (!state.tabla.length) {
        mostrarToast('No hay datos para exportar', 'error');
        return;
    }
    const headers = ['Pos', 'Equipo', 'PJ', 'PG', 'PE', 'PP', 'GF', 'GC', 'DIF', 'PTOS'];
    const rows = state.tabla.map(p => [
        p.posicion, `"${p.nombreEquipo}"`, p.partidosJugados, p.ganados, p.empatados,
        p.perdidos, p.golesFavor, p.golesContra, p.diferenciaGoles, p.puntos
    ].join(','));
    const csv = [headers.join(','), ...rows].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const link = document.createElement('a');
    link.href = URL.createObjectURL(blob);
    link.download = 'tabla_posiciones_futbol_microservicios.csv';
    link.click();
}

function avatarEscudo(nombre, sizeClass = 'w-8 h-8') {
    const norm = (nombre || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    const match = ESCUDOS_MAP.find(e => norm.includes(e.key));
    if (match) {
        return `<img src="${match.src}" alt="${esc(nombre)}" class="${sizeClass} object-contain shrink-0">`;
    }
    const iniciales = (nombre || 'FC').split(/\s+/).map(w => w[0]).join('').slice(0, 2).toUpperCase();
    return `<span class="${sizeClass} rounded-full bg-green-800 text-white font-extrabold text-xs inline-flex items-center justify-center shrink-0">${esc(iniciales)}</span>`;
}

function mostrarToast(mensaje, tipo = 'success') {
    const cont = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = `px-4 py-3 rounded-xl shadow-lg text-xs font-bold border flex items-center gap-2 ${
        tipo === 'error'
            ? 'bg-rose-600 text-white border-rose-700'
            : 'bg-green-900 text-white border-green-800'
    }`;
    el.innerHTML = `<i class="fa-solid ${tipo === 'error' ? 'fa-circle-exclamation' : 'fa-circle-check'}"></i><span>${esc(mensaje)}</span>`;
    cont.appendChild(el);
    setTimeout(() => el.remove(), 4500);
}

function esc(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
