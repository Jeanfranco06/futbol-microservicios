const adminState = {
    equipos: [],
    encuentros: [],
    tabla: []
};

document.addEventListener('DOMContentLoaded', () => {
    document.getElementById('adm-enc-fecha').value = new Date().toISOString().split('T')[0];

    document.getElementById('form-login').addEventListener('submit', (e) => {
        e.preventDefault();
        const u = document.getElementById('login-username').value.trim();
        const p = document.getElementById('login-password').value;
        if (u === 'admin' && p === 'admin123') {
            sessionStorage.setItem('futbol_admin_auth', u);
            mostrarDashboard(u);
        } else {
            mostrarAlerta('Credenciales incorrectas (usa admin / admin123)', true);
        }
    });

    document.getElementById('adm-form-club').addEventListener('submit', guardarClubAdmin);
    document.getElementById('adm-form-enc').addEventListener('submit', guardarEncAdmin);

    const saved = sessionStorage.getItem('futbol_admin_auth');
    if (saved) {
        mostrarDashboard(saved);
    }
});

function mostrarDashboard(usuario) {
    document.getElementById('admin-login-view').classList.add('hidden');
    document.getElementById('admin-dashboard-view').classList.remove('hidden');
    document.getElementById('admin-user-badge').textContent = `Sesión: ${usuario} · API Gateway (:8080)`;
    recargarAdmin();
}

function cerrarSesion() {
    sessionStorage.removeItem('futbol_admin_auth');
    document.getElementById('admin-dashboard-view').classList.add('hidden');
    document.getElementById('admin-login-view').classList.remove('hidden');
}

function cambiarSeccionAdmin(sec) {
    document.querySelectorAll('.admin-sec').forEach(s => s.classList.add('hidden'));
    const target = document.getElementById(`sec-${sec}`);
    if (target) target.classList.remove('hidden');

    document.querySelectorAll('.admin-tab').forEach(b => {
        b.classList.toggle('active', b.dataset.sec === sec);
    });
    if (sec === 'sistema') {
        cargarInfoSistema();
    }
}

async function fetchAdminJSON(url, options = {}) {
    const resp = await fetch(url, options);
    if (!resp.ok) {
        let msg = `Error HTTP ${resp.status}`;
        try {
            const err = await resp.json();
            msg = err.error || err.message || msg;
        } catch {}
        throw new Error(msg);
    }
    if (resp.status === 204) return null;
    return resp.json();
}

async function recargarAdmin() {
    try {
        const [equipos, encuentros, tabla] = await Promise.all([
            fetchAdminJSON('/api/equipos'),
            fetchAdminJSON('/api/encuentros'),
            fetchAdminJSON('/api/estadisticas/tabla-posiciones')
        ]);
        adminState.equipos = equipos || [];
        adminState.encuentros = encuentros || [];
        adminState.tabla = tabla || [];

        renderResumen();
        renderClubes();
        renderEncuentros();
        poblarSelectsAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

function renderResumen() {
    const goles = adminState.encuentros.reduce((acc, e) => acc + (e.golesLocal || 0) + (e.golesVisitante || 0), 0);
    document.getElementById('adm-kpi-clubes').textContent = adminState.equipos.length;
    document.getElementById('adm-kpi-partidos').textContent = adminState.encuentros.length;
    document.getElementById('adm-kpi-goles').textContent = goles;
    document.getElementById('adm-kpi-lider').textContent = adminState.tabla[0]?.nombreEquipo || '-';

    const tbody = document.getElementById('adm-tabla-body');
    if (!adminState.tabla.length) {
        tbody.innerHTML = '<tr><td colspan="10" class="py-6 text-slate-400">Sin posiciones registradas.</td></tr>';
        return;
    }
    tbody.innerHTML = adminState.tabla.map(p => `
        <tr class="hover:bg-slate-50">
            <td class="py-2.5 px-3 text-left font-bold">${p.posicion}</td>
            <td class="py-2.5 px-3 text-left font-bold text-slate-900">${esc(p.nombreEquipo)}</td>
            <td class="py-2.5 px-2">${p.partidosJugados}</td>
            <td class="py-2.5 px-2">${p.ganados}</td>
            <td class="py-2.5 px-2">${p.empatados}</td>
            <td class="py-2.5 px-2">${p.perdidos}</td>
            <td class="py-2.5 px-2">${p.golesFavor}</td>
            <td class="py-2.5 px-2">${p.golesContra}</td>
            <td class="py-2.5 px-2 font-semibold">${p.diferenciaGoles > 0 ? '+' + p.diferenciaGoles : p.diferenciaGoles}</td>
            <td class="py-2.5 px-3 text-right font-extrabold text-green-900">${p.puntos}</td>
        </tr>
    `).join('');
}

function renderClubes() {
    const tbody = document.getElementById('adm-clubes-body');
    if (!adminState.equipos.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="py-6 text-center text-slate-400">Sin clubes registrados.</td></tr>';
        return;
    }
    tbody.innerHTML = adminState.equipos.map(eq => `
        <tr class="hover:bg-slate-50">
            <td class="py-2.5 px-4 text-slate-500">#${eq.id}</td>
            <td class="py-2.5 px-4 font-bold text-slate-900">${esc(eq.nombre)}</td>
            <td class="py-2.5 px-4 text-slate-600">${esc(eq.estadio || '-')}</td>
            <td class="py-2.5 px-4 text-slate-600">${esc(eq.ciudad || '-')}</td>
            <td class="py-2.5 px-4 text-slate-600">${esc(eq.directorTecnico || '-')}</td>
            <td class="py-2.5 px-4 text-right space-x-1">
                <button type="button" onclick="editarClubAdmin(${eq.id})" class="px-2.5 py-1 text-xs rounded border border-slate-300 hover:bg-slate-100">Editar</button>
                <button type="button" onclick="eliminarClubAdmin(${eq.id})" class="px-2.5 py-1 text-xs rounded border border-rose-200 text-rose-600 hover:bg-rose-50">Eliminar</button>
            </td>
        </tr>
    `).join('');
}

function renderEncuentros() {
    const tbody = document.getElementById('adm-encuentros-body');
    const ordenados = [...adminState.encuentros].sort((a, b) => (b.id || 0) - (a.id || 0));
    if (!ordenados.length) {
        tbody.innerHTML = '<tr><td colspan="5" class="py-6 text-center text-slate-400">Sin encuentros registrados.</td></tr>';
        return;
    }
    tbody.innerHTML = ordenados.map(e => `
        <tr class="hover:bg-slate-50">
            <td class="py-2.5 px-4 font-bold text-green-800">J${e.jornada || 1}</td>
            <td class="py-2.5 px-4 font-semibold text-slate-900">
                ${esc(e.equipoLocalNombre)} <span class="mx-1.5 px-2 py-0.5 rounded bg-slate-900 text-white font-extrabold">${e.golesLocal} - ${e.golesVisitante}</span> ${esc(e.equipoVisitanteNombre)}
            </td>
            <td class="py-2.5 px-4 text-slate-600">${esc(e.fecha || '')}</td>
            <td class="py-2.5 px-4 text-slate-600">${esc(e.estadio || '-')}</td>
            <td class="py-2.5 px-4 text-right space-x-1">
                <button type="button" onclick="editarEncAdmin(${e.id})" class="px-2.5 py-1 text-xs rounded border border-slate-300 hover:bg-slate-100">Editar</button>
                <button type="button" onclick="eliminarEncAdmin(${e.id})" class="px-2.5 py-1 text-xs rounded border border-rose-200 text-rose-600 hover:bg-rose-50">Eliminar</button>
            </td>
        </tr>
    `).join('');
}

function poblarSelectsAdmin() {
    const opts = adminState.equipos.map(e => `<option value="${e.id}">${esc(e.nombre)}</option>`).join('');
    const sL = document.getElementById('adm-enc-local');
    const sV = document.getElementById('adm-enc-visitante');
    sL.innerHTML = opts || '<option value="">Sin clubes</option>';
    sV.innerHTML = opts || '<option value="">Sin clubes</option>';
    if (adminState.equipos.length > 1) sV.selectedIndex = 1;
}

async function guardarClubAdmin(e) {
    e.preventDefault();
    const id = document.getElementById('adm-club-id').value;
    const payload = {
        nombre: document.getElementById('adm-club-nombre').value.trim(),
        estadio: document.getElementById('adm-club-estadio').value.trim(),
        ciudad: document.getElementById('adm-club-ciudad').value.trim(),
        directorTecnico: document.getElementById('adm-club-dt').value.trim()
    };
    try {
        if (id) {
            await fetchAdminJSON(`/api/equipos/${id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
            mostrarAlerta('Club actualizado en equipo-service');
            cancelarEdicionClub();
        } else {
            await fetchAdminJSON('/api/equipos', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
            mostrarAlerta(`Club "${payload.nombre}" creado en equipo-service`);
            document.getElementById('adm-form-club').reset();
        }
        await recargarAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

function editarClubAdmin(id) {
    const eq = adminState.equipos.find(x => x.id === id);
    if (!eq) return;
    document.getElementById('adm-club-id').value = eq.id;
    document.getElementById('adm-club-nombre').value = eq.nombre || '';
    document.getElementById('adm-club-estadio').value = eq.estadio || '';
    document.getElementById('adm-club-ciudad').value = eq.ciudad || '';
    document.getElementById('adm-club-dt').value = eq.directorTecnico || '';
    document.getElementById('adm-club-titulo').textContent = `Editando Club #${eq.id}`;
    document.getElementById('adm-btn-club-texto').textContent = 'Actualizar Club';
    document.getElementById('adm-btn-cancelar-club').classList.remove('hidden');
}

function cancelarEdicionClub() {
    document.getElementById('adm-club-id').value = '';
    document.getElementById('adm-form-club').reset();
    document.getElementById('adm-club-titulo').textContent = 'Registrar Club';
    document.getElementById('adm-btn-club-texto').textContent = 'Guardar Club';
    document.getElementById('adm-btn-cancelar-club').classList.add('hidden');
}

async function eliminarClubAdmin(id) {
    if (!confirm('¿Eliminar este club?')) return;
    try {
        await fetchAdminJSON(`/api/equipos/${id}`, { method: 'DELETE' });
        mostrarAlerta('Club eliminado');
        await recargarAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

async function guardarEncAdmin(e) {
    e.preventDefault();
    const id = document.getElementById('adm-enc-id').value;
    const payload = {
        jornada: Number(document.getElementById('adm-enc-jornada').value),
        equipoLocalId: Number(document.getElementById('adm-enc-local').value),
        equipoVisitanteId: Number(document.getElementById('adm-enc-visitante').value),
        golesLocal: Number(document.getElementById('adm-enc-gl').value),
        golesVisitante: Number(document.getElementById('adm-enc-gv').value),
        fecha: document.getElementById('adm-enc-fecha').value,
        estadio: document.getElementById('adm-enc-estadio').value.trim() || null
    };
    try {
        if (id) {
            await fetchAdminJSON(`/api/encuentros/${id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
            mostrarAlerta('Encuentro actualizado y tabla recalculada');
            cancelarEdicionEnc();
        } else {
            await fetchAdminJSON('/api/encuentros', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
            mostrarAlerta('Resultado registrado en encuentro-service y notificado a estadistica-service');
            document.getElementById('adm-enc-gl').value = 0;
            document.getElementById('adm-enc-gv').value = 0;
            document.getElementById('adm-enc-estadio').value = '';
        }
        await recargarAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

function editarEncAdmin(id) {
    const e = adminState.encuentros.find(x => x.id === id);
    if (!e) return;
    document.getElementById('adm-enc-id').value = e.id;
    document.getElementById('adm-enc-local').value = e.equipoLocalId;
    document.getElementById('adm-enc-visitante').value = e.equipoVisitanteId;
    document.getElementById('adm-enc-gl').value = e.golesLocal;
    document.getElementById('adm-enc-gv').value = e.golesVisitante;
    document.getElementById('adm-enc-jornada').value = e.jornada || 1;
    document.getElementById('adm-enc-fecha').value = e.fecha || '';
    document.getElementById('adm-enc-estadio').value = e.estadio || '';
    document.getElementById('adm-enc-titulo').textContent = `Editando Encuentro #${e.id}`;
    document.getElementById('adm-btn-enc-texto').textContent = 'Actualizar';
    document.getElementById('adm-btn-cancelar-enc').classList.remove('hidden');
}

function cancelarEdicionEnc() {
    document.getElementById('adm-enc-id').value = '';
    document.getElementById('adm-enc-gl').value = 0;
    document.getElementById('adm-enc-gv').value = 0;
    document.getElementById('adm-enc-estadio').value = '';
    document.getElementById('adm-enc-titulo').textContent = 'Registrar Resultado de Encuentro';
    document.getElementById('adm-btn-enc-texto').textContent = 'Registrar';
    document.getElementById('adm-btn-cancelar-enc').classList.add('hidden');
}

async function eliminarEncAdmin(id) {
    if (!confirm(`¿Eliminar el encuentro #${id}?`)) return;
    try {
        await fetchAdminJSON(`/api/encuentros/${id}`, { method: 'DELETE' });
        mostrarAlerta('Encuentro eliminado y tabla recalculada');
        await recargarAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

async function recalcularTablaAdmin() {
    try {
        await fetchAdminJSON('/api/estadisticas/recalcular', { method: 'POST' });
        mostrarAlerta('Tabla de posiciones recalculada vía Eureka');
        await recargarAdmin();
    } catch (err) {
        mostrarAlerta(err.message, true);
    }
}

function exportarAdminTablaCSV() {
    if (!adminState.tabla.length) return;
    const headers = ['Pos', 'Club', 'PJ', 'PG', 'PE', 'PP', 'GF', 'GC', 'DG', 'PTS'];
    const rows = adminState.tabla.map(p => [
        p.posicion, `"${p.nombreEquipo}"`, p.partidosJugados, p.ganados, p.empatados,
        p.perdidos, p.golesFavor, p.golesContra, p.diferenciaGoles, p.puntos
    ].join(','));
    const blob = new Blob([[headers.join(','), ...rows].join('\n')], { type: 'text/csv;charset=utf-8;' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'posiciones_admin.csv';
    a.click();
}

async function cargarInfoSistema() {
    const servicios = [
        { nombre: 'equipo-service', url: '/api/equipos/info' },
        { nombre: 'encuentro-service', url: '/api/encuentros/info' },
        { nombre: 'estadistica-service', url: '/api/estadisticas/info' }
    ];
    const res = await Promise.all(servicios.map(async s => {
        try {
            return { ...s, ok: true, data: await fetchAdminJSON(s.url) };
        } catch {
            return { ...s, ok: false };
        }
    }));

    document.getElementById('adm-servicios-grid').innerHTML = res.map(s => `
        <div class="border border-slate-200 rounded-lg p-3.5 bg-slate-50">
            <div class="flex items-center justify-between">
                <span class="font-bold text-sm text-slate-900">${esc(s.nombre)}</span>
                <span class="text-[11px] font-bold px-2 py-0.5 rounded-full ${s.ok ? 'bg-green-100 text-green-800' : 'bg-rose-100 text-rose-700'}">${s.ok ? 'UP' : 'DOWN'}</span>
            </div>
            ${s.ok
                ? `<p class="text-xs font-mono text-slate-600 mt-1.5">${esc(s.data.instanceIp)}:${esc(s.data.port)} (${esc(s.data.hostname)})</p>`
                : `<p class="text-xs text-rose-600 mt-1.5">Sin respuesta</p>`}
        </div>
    `).join('');

    const [cfgEnc, cfgEst] = await Promise.all([
        fetchAdminJSON('/api/encuentros/configuracion').catch(() => null),
        fetchAdminJSON('/api/estadisticas/configuracion').catch(() => null)
    ]);
    document.getElementById('adm-config-grid').innerHTML = `
        <div class="border border-slate-200 rounded-lg p-4 bg-slate-50 text-xs space-y-1">
            <div class="font-bold text-slate-900 text-sm mb-1">encuentro-service.yml</div>
            ${cfgEnc ? `<div>Goles máximos permitidos: <strong>${cfgEnc.golesMaximosPermitidos}</strong></div><div>Mensaje: ${esc(cfgEnc.mensaje)}</div>` : '<div class="text-slate-400">No disponible</div>'}
        </div>
        <div class="border border-slate-200 rounded-lg p-4 bg-slate-50 text-xs space-y-1">
            <div class="font-bold text-slate-900 text-sm mb-1">estadistica-service.yml</div>
            ${cfgEst ? `<div>Victoria: <strong>${cfgEst.puntosVictoria} pts</strong> · Empate: <strong>${cfgEst.puntosEmpate} pt</strong> · Derrota: <strong>${cfgEst.puntosDerrota} pts</strong></div><div>Mensaje: ${esc(cfgEst.mensaje)}</div>` : '<div class="text-slate-400">No disponible</div>'}
        </div>
    `;
}

async function probarBalanceo() {
    const box = document.getElementById('adm-lb-resultado');
    box.classList.remove('hidden');
    box.innerHTML = '<div>Enviando 6 peticiones secuenciales a GET /api/equipos/info...</div>';
    const lineas = [];
    for (let i = 1; i <= 6; i++) {
        try {
            const info = await fetchAdminJSON('/api/equipos/info');
            lineas.push(`<div>#${i} -> ${esc(info.service)} | ${esc(info.instanceIp)}:${esc(info.port)} | host=${esc(info.hostname)}</div>`);
        } catch (err) {
            lineas.push(`<div class="text-rose-400">#${i} -> Error: ${esc(err.message)}</div>`);
        }
    }
    box.innerHTML = lineas.join('');
}

function mostrarAlerta(texto, esError = false) {
    const box = document.getElementById('admin-alert');
    box.textContent = texto;
    box.className = `fixed top-4 right-4 z-50 max-w-md px-4 py-3 rounded-lg shadow-lg text-sm font-semibold ${
        esError ? 'bg-rose-600 text-white' : 'bg-green-900 text-white'
    }`;
    box.classList.remove('hidden');
    setTimeout(() => box.classList.add('hidden'), 4000);
}

function esc(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
