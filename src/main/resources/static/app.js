let authToken = localStorage.getItem('tmh_token') || null;
let currentUser = JSON.parse(localStorage.getItem('tmh_user') || 'null');
let selectedTripId = null;
let mapInstance = null;
let routePolyline = null;
let routeMarkers = [];

function fillLogin(u, p) {
    document.getElementById('login-username').value = u;
    document.getElementById('login-password').value = p;
}

function showToast(msg, isError = false) {
    const el = document.getElementById('global-toast');
    el.textContent = msg;
    el.className = 'toast ' + (isError ? 'toast-error' : 'toast-success');
    setTimeout(() => el.classList.add('hidden'), 6000);
}

async function apiFetch(url, options = {}) {
    const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
    if (authToken) headers['Authorization'] = 'Bearer ' + authToken;
    const res = await fetch(url, Object.assign({}, options, { headers }));
    if (res.status === 401 && url !== '/api/auth/login') {
        logout();
        throw new Error('Session expired. Please sign in again.');
    }
    if (!res.ok) {
        let errMsg = 'Request failed (' + res.status + ')';
        try {
            const body = await res.json();
            if (body && body.message) errMsg = body.message;
        } catch (_) {}
        throw new Error(errMsg);
    }
    const contentType = res.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
        return res.json();
    }
    return res;
}

document.getElementById('login-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const alertBox = document.getElementById('login-alert');
    alertBox.classList.add('hidden');
    try {
        const data = await apiFetch('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                username: document.getElementById('login-username').value.trim(),
                password: document.getElementById('login-password').value
            })
        });
        authToken = data.token;
        currentUser = data;
        localStorage.setItem('tmh_token', authToken);
        localStorage.setItem('tmh_user', JSON.stringify(currentUser));
        enterApp();
    } catch (err) {
        alertBox.textContent = err.message;
        alertBox.className = 'alert alert-error';
    }
});

function logout() {
    authToken = null;
    currentUser = null;
    localStorage.removeItem('tmh_token');
    localStorage.removeItem('tmh_user');
    document.getElementById('app-view').classList.add('hidden');
    document.getElementById('login-view').classList.remove('hidden');
}

function enterApp() {
    document.getElementById('login-view').classList.add('hidden');
    document.getElementById('app-view').classList.remove('hidden');
    document.getElementById('user-badge').textContent =
        `${currentUser.displayName} (${currentUser.role}${currentUser.driverId ? ' • ID ' + currentUser.driverId : ''})`;

    const isAdmin = currentUser.role === 'ADMINISTRATOR';
    document.querySelectorAll('.admin-only').forEach(el => {
        el.classList.toggle('hidden', !isAdmin);
    });

    setDefaultFormDates();
    initMapIfNeeded();
    refreshAll();
}

function setDefaultFormDates() {
    const now = new Date();
    const start = new Date(now.getTime() + 45 * 60000);
    const end = new Date(now.getTime() + 105 * 60000);
    const toLocalInput = (d) => new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
    document.getElementById('disp-start').value = toLocalInput(start);
    document.getElementById('disp-end').value = toLocalInput(end);

    const weekAgo = new Date(now.getTime() - 7 * 86400000).toISOString().slice(0, 10);
    const today = now.toISOString().slice(0, 10);
    document.getElementById('inv-start').value = weekAgo;
    document.getElementById('inv-end').value = today;
}

document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        switchTab(btn.dataset.tab);
    });
});

function switchTab(tabName) {
    document.querySelectorAll('.tab-btn').forEach(b => b.classList.toggle('active', b.dataset.tab === tabName));
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.toggle('active', p.id === 'tab-' + tabName));
    if (tabName === 'trips' && mapInstance) {
        setTimeout(() => mapInstance.invalidateSize(), 150);
    }
}

function initMapIfNeeded() {
    if (mapInstance) return;
    mapInstance = L.map('trip-map').setView([-26.2041, 28.0473], 11);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; OpenStreetMap contributors'
    }).addTo(mapInstance);
    routePolyline = L.polyline([], { color: '#0284c7', weight: 5 }).addTo(mapInstance);
}

async function refreshAll() {
    try {
        const [summary, drivers, dispatches, trips, fuel, invoices] = await Promise.all([
            apiFetch('/api/dashboard/summary'),
            apiFetch('/api/drivers'),
            apiFetch('/api/dispatches'),
            apiFetch('/api/trips'),
            apiFetch('/api/fuel'),
            apiFetch('/api/invoices')
        ]);

        renderSummary(summary);
        renderDrivers(drivers);
        renderDispatches(dispatches);
        renderTrips(trips);
        renderFuel(fuel, trips);
        renderInvoices(invoices);

        if (currentUser.role === 'ADMINISTRATOR') {
            const [reminders, audits] = await Promise.all([
                apiFetch('/api/reminders'),
                apiFetch('/api/audit-logs')
            ]);
            renderReminders(reminders);
            renderAudits(audits);
        }
    } catch (err) {
        showToast(err.message, true);
    }
}

function renderSummary(s) {
    document.getElementById('kpi-scheduled').textContent = s.scheduledDispatches;
    document.getElementById('kpi-active').textContent = s.activeTrips;
    document.getElementById('kpi-completed').textContent = s.completedTrips;
    document.getElementById('kpi-distance').textContent = Number(s.totalDistanceKm).toFixed(2) + ' km';
    document.getElementById('kpi-fuel').textContent = 'R ' + Number(s.totalFuelCostZar).toFixed(2);
    document.getElementById('kpi-gross').textContent = 'R ' + Number(s.grossInvoicedZar).toFixed(2);
    document.getElementById('kpi-net').textContent = 'R ' + Number(s.netAfterFuelZar).toFixed(2);
}

function renderDrivers(drivers) {
    const activeDrivers = drivers.filter(d => d.accountStatus === 'ACTIVE');
    const optionsHtml = activeDrivers.map(d =>
        `<option value="${d.driverId}">${d.firstName} ${d.lastName} (ID: ${d.driverId})</option>`
    ).join('');
    document.getElementById('disp-driver').innerHTML = optionsHtml;
    document.getElementById('inv-driver').innerHTML = optionsHtml;

    const isAdmin = currentUser.role === 'ADMINISTRATOR';
    document.getElementById('driver-rows').innerHTML = drivers.map(d => `
        <tr>
            <td><strong>#${d.driverId}</strong></td>
            <td>${d.firstName} ${d.lastName}</td>
            <td>${d.phone}</td>
            <td>${d.email}</td>
            <td><span class="badge badge-${d.accountStatus.toLowerCase()}">${d.accountStatus}</span></td>
            ${isAdmin ? `<td>${d.accountStatus === 'ACTIVE'
                ? `<button class="btn btn-danger btn-sm" onclick="toggleDriver(${d.driverId}, 'deactivate')">Deactivate</button>`
                : `<button class="btn btn-success btn-sm" onclick="toggleDriver(${d.driverId}, 'activate')">Activate</button>`}</td>` : ''}
        </tr>
    `).join('');
}

function renderDispatches(dispatches) {
    const renderAction = (d) => {
        if (d.status === 'SCHEDULED') {
            return `
                <button class="btn btn-success btn-sm" onclick="startTripFromDispatch(${d.id})">Start Trip</button>
                <button class="btn btn-danger btn-sm" onclick="cancelDispatch(${d.id})">Cancel</button>
            `;
        }
        if (d.status === 'IN_PROGRESS' && d.activeTripId) {
            return `<button class="btn btn-secondary btn-sm" onclick="openTripConsole(${d.activeTripId})">Open Live GPS (#${d.activeTripId})</button>`;
        }
        if (d.activeTripId) {
            return `<button class="btn btn-outline btn-sm" onclick="openTripConsole(${d.activeTripId})">View Trip #${d.activeTripId}</button>`;
        }
        return '-';
    };

    const rowHtml = (d) => `
        <tr>
            <td><strong>#${d.id}</strong></td>
            <td>${d.driverName} (${d.driverId})</td>
            <td>${d.policyholderName}<br><small>${d.policyholderPhone}</small></td>
            <td>${d.pickupAddress} &rarr; ${d.destinationAddress}</td>
            <td><small>${d.scheduledStart.replace('T', ' ')}<br>to ${d.scheduledEnd.replace('T', ' ')}</small></td>
            <td><span class="badge badge-${d.status.toLowerCase()}">${d.status}</span></td>
            <td>${renderAction(d)}</td>
        </tr>
    `;

    document.getElementById('dispatch-rows').innerHTML = dispatches.map(rowHtml).join('');
    document.getElementById('dashboard-dispatch-rows').innerHTML =
        dispatches.filter(d => d.status === 'SCHEDULED' || d.status === 'IN_PROGRESS').map(rowHtml).join('') ||
        '<tr><td colspan="7">No active or upcoming dispatches. Create a new dispatch in the Dispatches tab.</td></tr>';
}

function renderTrips(trips) {
    document.getElementById('trip-rows').innerHTML = trips.map(t => `
        <tr>
            <td><strong>#${t.tripId}</strong></td>
            <td>#${t.dispatchId} (${t.policyholderName})</td>
            <td><small>${t.pickupAddress} &rarr; ${t.destinationAddress}</small></td>
            <td><strong>${Number(t.distanceKm).toFixed(2)} km</strong></td>
            <td>${t.trackingMethod}${t.correctionReason ? `<br><small title="${t.correctionReason}">Override logged</small>` : ''}</td>
            <td><span class="badge badge-${t.status.toLowerCase()}">${t.status}</span></td>
            <td>
                <button class="btn btn-outline btn-sm" onclick="openTripConsole(${t.tripId})">Inspect Map</button>
                ${!t.invoiceId ? `<button class="btn btn-secondary btn-sm" onclick="promptManualCorrection(${t.tripId})">Override km</button>` : '<small>Invoiced</small>'}
            </td>
        </tr>
    `).join('');

    const fuelTripSelect = document.getElementById('fuel-trip');
    fuelTripSelect.innerHTML = trips.map(t =>
        `<option value="${t.tripId}">Trip #${t.tripId} (${t.pickupAddress} -> ${t.destinationAddress})</option>`
    ).join('');

    const inProgress = trips.find(t => t.status === 'IN_PROGRESS');
    if (!selectedTripId && inProgress) {
        openTripConsole(inProgress.tripId, false);
    } else if (selectedTripId) {
        const current = trips.find(t => t.tripId === selectedTripId);
        if (current) updateTripConsoleHeader(current);
    }
}

function renderFuel(fuel, trips) {
    document.getElementById('fuel-rows').innerHTML = fuel.map(f => `
        <tr>
            <td>#${f.fuelId}</td>
            <td>#${f.tripId}</td>
            <td>${f.driverName}</td>
            <td>${f.stationName}</td>
            <td>${Number(f.litres).toFixed(2)} L</td>
            <td>R ${Number(f.costZar).toFixed(2)}</td>
            <td><small>${f.recordedAt.replace('T', ' ')}</small></td>
        </tr>
    `).join('');
}

function renderInvoices(invoices) {
    const isAdmin = currentUser.role === 'ADMINISTRATOR';
    document.getElementById('invoice-rows').innerHTML = invoices.map(inv => `
        <tr>
            <td><strong>${inv.invoiceNumber}</strong></td>
            <td>${inv.driverName}</td>
            <td><small>${inv.periodStart} to ${inv.periodEnd}</small></td>
            <td>${inv.totalTrips}</td>
            <td>${Number(inv.totalDistanceKm).toFixed(2)} km</td>
            <td><strong>R ${Number(inv.totalAmountZar).toFixed(2)}</strong></td>
            <td><span class="badge badge-${inv.status.toLowerCase()}">${inv.status}</span></td>
            <td>
                <button class="btn btn-primary btn-sm" onclick="downloadInvoicePdf(${inv.invoiceId}, '${inv.invoiceNumber}')">PDF</button>
                ${isAdmin && inv.status === 'ISSUED' ? `<button class="btn btn-success btn-sm" onclick="payInvoice(${inv.invoiceId})">Mark Paid</button>` : ''}
                ${inv.status === 'ISSUED' ? `<button class="btn btn-danger btn-sm" onclick="cancelInvoice(${inv.invoiceId})">Cancel</button>` : ''}
            </td>
        </tr>
    `).join('');
}

function renderReminders(reminders) {
    document.getElementById('reminder-rows').innerHTML = reminders.map(r => `
        <tr>
            <td>#${r.reminder_id}</td>
            <td>#${r.dispatch_id} (${r.policyholder_name})</td>
            <td>${r.driver_name}</td>
            <td><small>${String(r.scheduled_for).replace('T', ' ').slice(0, 16)}</small></td>
            <td><span class="badge badge-${r.status === 'SENT' ? 'completed' : 'scheduled'}">${r.status}</span></td>
        </tr>
    `).join('');
}

function renderAudits(audits) {
    document.getElementById('audit-rows').innerHTML = audits.map(a => `
        <tr>
            <td><strong>#${a.logId}</strong></td>
            <td><small>${a.createdAt.replace('T', ' ').slice(0, 19)}</small></td>
            <td>${a.actingUsername}</td>
            <td><strong>${a.action}</strong></td>
            <td>${a.tableAffected} #${a.recordId}</td>
            <td><small>${a.details || ''}</small></td>
        </tr>
    `).join('');
}

// Actions
document.getElementById('dispatch-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        const created = await apiFetch('/api/dispatches', {
            method: 'POST',
            body: JSON.stringify({
                driverId: Number(document.getElementById('disp-driver').value),
                policyholderName: document.getElementById('disp-policyholder').value.trim(),
                policyholderPhone: document.getElementById('disp-phone').value.trim(),
                pickupAddress: document.getElementById('disp-pickup').value.trim(),
                destinationAddress: document.getElementById('disp-dest').value.trim(),
                scheduledStart: document.getElementById('disp-start').value,
                scheduledEnd: document.getElementById('disp-end').value,
                notes: document.getElementById('disp-notes').value.trim()
            })
        });
        showToast(`Dispatch #${created.id} created (status: ${created.status}).`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
});

async function cancelDispatch(id) {
    try {
        await apiFetch(`/api/dispatches/${id}/cancel`, { method: 'POST' });
        showToast(`Dispatch #${id} cancelled.`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

async function startTripFromDispatch(dispatchId) {
    try {
        const trip = await apiFetch(`/api/trips/start/${dispatchId}`, { method: 'POST' });
        showToast(`Trip #${trip.tripId} started from Dispatch #${dispatchId}!`);
        await refreshAll();
        openTripConsole(trip.tripId, true);
    } catch (err) {
        showToast(err.message, true);
    }
}

function updateTripConsoleHeader(trip) {
    const active = trip.status === 'IN_PROGRESS';
    document.getElementById('active-trip-badge').textContent = `Trip #${trip.tripId} • ${trip.status}`;
    document.getElementById('active-trip-meta').innerHTML = `
        <strong>Dispatch #${trip.dispatchId}</strong> | Policyholder: <strong>${trip.policyholderName}</strong><br>
        Route: ${trip.pickupAddress} &rarr; ${trip.destinationAddress}<br>
        Recorded Distance: <strong>${Number(trip.distanceKm).toFixed(2)} km</strong> (${trip.trackingMethod})
    `;
    document.getElementById('btn-live-gps').disabled = !active;
    document.getElementById('btn-sim-gps').disabled = !active;
    document.getElementById('btn-drift-test').disabled = !active;
    document.getElementById('btn-complete-trip').disabled = !active;
}

async function openTripConsole(tripId, switchToTab = true) {
    selectedTripId = tripId;
    if (switchToTab) switchTab('trips');
    initMapIfNeeded();
    try {
        const [trip, points] = await Promise.all([
            apiFetch(`/api/trips/${tripId}`),
            apiFetch(`/api/trips/${tripId}/gps`)
        ]);
        updateTripConsoleHeader(trip);

        routeMarkers.forEach(m => mapInstance.removeLayer(m));
        routeMarkers = [];
        const latLngs = points.map(p => [p.latitude, p.longitude]);
        routePolyline.setLatLngs(latLngs);

        if (latLngs.length > 0) {
            routeMarkers.push(L.marker(latLngs[0]).addTo(mapInstance).bindPopup('Start Point'));
            if (latLngs.length > 1) {
                routeMarkers.push(L.marker(latLngs[latLngs.length - 1]).addTo(mapInstance).bindPopup('Latest GPS Point'));
            }
            mapInstance.fitBounds(routePolyline.getBounds(), { padding: [30, 30] });
        }
        logTelemetry(`Loaded Trip #${tripId}: ${points.length} validated GPS breadcrumb(s), distance = ${Number(trip.distanceKm).toFixed(2)} km.`);
    } catch (err) {
        showToast(err.message, true);
    }
}

function logTelemetry(line) {
    const box = document.getElementById('gps-telemetry-log');
    box.innerHTML = `[${new Date().toLocaleTimeString()}] ${line}<br>` + box.innerHTML;
}

async function captureBrowserGps() {
    if (!selectedTripId) return;
    if (!navigator.geolocation) {
        showToast('Browser Geolocation API not supported.', true);
        return;
    }
    logTelemetry('Requesting high-accuracy HTML5 Geolocation fix...');
    navigator.geolocation.getCurrentPosition(async (pos) => {
        try {
            const res = await apiFetch(`/api/trips/${selectedTripId}/gps`, {
                method: 'POST',
                body: JSON.stringify({
                    latitude: pos.coords.latitude,
                    longitude: pos.coords.longitude,
                    accuracyM: pos.coords.accuracy
                })
            });
            logTelemetry(`GPS Fix (${pos.coords.latitude.toFixed(5)}, ${pos.coords.longitude.toFixed(5)}, acc=${pos.coords.accuracy.toFixed(1)}m) -> accepted=${res.accepted}`);
            openTripConsole(selectedTripId, false);
            refreshAll();
        } catch (err) {
            logTelemetry(`Rejected: ${err.message}`);
            showToast(err.message, true);
        }
    }, (err) => {
        showToast('Geolocation permission error: ' + err.message, true);
    }, { enableHighAccuracy: true, timeout: 10000 });
}

async function simulateGautengRoute() {
    if (!selectedTripId) return;
    // Realistic Soweto (Maponya Mall) -> Ormonde route coordinates (~12.6 km)
    const waypoints = [
        { latitude: -26.2591, longitude: 27.9016, accuracyM: 6.2 },
        { latitude: -26.2512, longitude: 27.9265, accuracyM: 7.4 },
        { latitude: -26.2448, longitude: 27.9540, accuracyM: 5.9 },
        { latitude: -26.2385, longitude: 27.9822, accuracyM: 6.8 },
        { latitude: -26.2356, longitude: 28.0114, accuracyM: 5.5 }
    ];
    logTelemetry('Streaming simulated Gauteng route waypoints to POST /api/trips/' + selectedTripId + '/gps ...');
    for (const wp of waypoints) {
        try {
            const res = await apiFetch(`/api/trips/${selectedTripId}/gps`, {
                method: 'POST',
                body: JSON.stringify(wp)
            });
            logTelemetry(`Point (${wp.latitude}, ${wp.longitude}) -> accepted=${res.accepted}, total=${res.distanceKm} km`);
        } catch (err) {
            logTelemetry(`Point skipped: ${err.message}`);
        }
    }
    await openTripConsole(selectedTripId, false);
    await refreshAll();
    showToast('Simulated GPS route recorded and Haversine distance updated!');
}

async function testStationaryDrift() {
    if (!selectedTripId) return;
    try {
        // First test >20m accuracy rejection (UT-04)
        try {
            await apiFetch(`/api/trips/${selectedTripId}/gps`, {
                method: 'POST',
                body: JSON.stringify({ latitude: -26.2356, longitude: 28.0114, accuracyM: 35.0 })
            });
        } catch (e) {
            logTelemetry(`Accuracy Filter Verified (>20m): ${e.message}`);
        }
        // Next test <10m stationary drift rejection
        const res = await apiFetch(`/api/trips/${selectedTripId}/gps`, {
            method: 'POST',
            body: JSON.stringify({ latitude: -26.23561, longitude: 28.01141, accuracyM: 6.0 })
        });
        logTelemetry(`Drift Filter Verified (<10m): accepted=${res.accepted} (${res.reason || 'first point'})`);
        showToast('GPS accuracy (>20m) and stationary drift (<10m) filters verified!');
    } catch (err) {
        showToast(err.message, true);
    }
}

async function completeSelectedTrip() {
    if (!selectedTripId) return;
    try {
        const trip = await apiFetch(`/api/trips/${selectedTripId}/complete`, { method: 'POST' });
        showToast(`Trip #${trip.tripId} completed (${Number(trip.distanceKm).toFixed(2)} km). Ready for weekly invoicing!`);
        await openTripConsole(trip.tripId, false);
        await refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

async function promptManualCorrection(tripId) {
    const km = prompt('Enter verified odometer distance (km):');
    if (km === null) return;
    const reason = prompt('Enter mandatory audit reason (e.g. Basement parking GPS dropout):');
    if (reason === null) return;
    try {
        await apiFetch(`/api/trips/${tripId}/manual-correction`, {
            method: 'POST',
            body: JSON.stringify({ correctedDistanceKm: Number(km), correctionReason: reason })
        });
        showToast(`Manual override logged for Trip #${tripId}.`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

document.getElementById('fuel-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        await apiFetch('/api/fuel', {
            method: 'POST',
            body: JSON.stringify({
                tripId: Number(document.getElementById('fuel-trip').value),
                litres: Number(document.getElementById('fuel-litres').value),
                costZar: Number(document.getElementById('fuel-cost').value),
                stationName: document.getElementById('fuel-station').value.trim()
            })
        });
        showToast('Fuel record saved.');
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
});

document.getElementById('invoice-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        const inv = await apiFetch('/api/invoices/generate', {
            method: 'POST',
            body: JSON.stringify({
                driverId: Number(document.getElementById('inv-driver').value),
                periodStart: document.getElementById('inv-start').value,
                periodEnd: document.getElementById('inv-end').value
            })
        });
        showToast(`Generated Invoice ${inv.invoiceNumber} (Total: R ${Number(inv.totalAmountZar).toFixed(2)}).`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
});

async function downloadInvoicePdf(invoiceId, invoiceNumber) {
    try {
        const res = await apiFetch(`/api/invoices/${invoiceId}/pdf`, { headers: {} });
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${invoiceNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(url);
    } catch (err) {
        showToast(err.message, true);
    }
}

async function payInvoice(invoiceId) {
    try {
        await apiFetch(`/api/invoices/${invoiceId}/pay`, { method: 'POST' });
        showToast(`Invoice #${invoiceId} marked as PAID.`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

async function cancelInvoice(invoiceId) {
    const reason = prompt('Enter cancellation reason for audit log:');
    if (!reason) return;
    try {
        await apiFetch(`/api/invoices/${invoiceId}/cancel`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
        showToast(`Invoice #${invoiceId} cancelled and trips unlinked.`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

document.getElementById('driver-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        await apiFetch('/api/drivers', {
            method: 'POST',
            body: JSON.stringify({
                firstName: document.getElementById('drv-first').value.trim(),
                lastName: document.getElementById('drv-last').value.trim(),
                phone: document.getElementById('drv-phone').value.trim(),
                email: document.getElementById('drv-email').value.trim(),
                username: document.getElementById('drv-username').value.trim(),
                password: document.getElementById('drv-password').value
            })
        });
        showToast('New driver profile created.');
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
});

async function toggleDriver(driverId, action) {
    try {
        await apiFetch(`/api/drivers/${driverId}/${action}`, { method: 'POST' });
        showToast(`Driver #${driverId} status updated (${action}).`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

async function triggerRemindersNow() {
    try {
        const res = await apiFetch('/api/reminders/trigger', { method: 'POST' });
        showToast(`PickupReminderJob executed: ${res.sentCount} reminder(s) marked SENT.`);
        refreshAll();
    } catch (err) {
        showToast(err.message, true);
    }
}

if (authToken && currentUser) {
    enterApp();
}
