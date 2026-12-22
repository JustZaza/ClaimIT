'use strict';

let me = null;
const main = document.getElementById('main');

/** Builds an element. Text is always inserted as text, never as HTML. */
function h(tag, attrs, ...children) {
    const el = document.createElement(tag);
    for (const [key, value] of Object.entries(attrs || {})) {
        if (value === false || value == null) continue;
        if (key.startsWith('on')) el.addEventListener(key.slice(2), value);
        else el.setAttribute(key, value === true ? '' : value);
    }
    el.append(...children.flat(Infinity).filter(c => c !== null && c !== undefined && c !== false));
    return el;
}

function say(text, isError) {
    const box = document.getElementById('message');
    box.textContent = text || '';
    box.className = isError ? 'error' : '';
    box.hidden = !text;
}

const csrfToken = () => decodeURIComponent((document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/) || [])[1] || '');

async function api(path, method = 'GET', body) {
    const headers = {};
    if (method !== 'GET') {
        await fetch('/api/auth/csrf');
        headers['X-XSRF-TOKEN'] = csrfToken();
    }
    if (body && !(body instanceof FormData) && !(body instanceof URLSearchParams)) {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(body);
    }
    const res = await fetch('/api' + path, { method, headers, body });
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
        if (res.status === 401 && path !== '/auth/login' && me) { me = null; render(); }
        const fallback = res.status === 401 ? 'Email or password is incorrect.' : 'Request failed (' + res.status + ').';
        throw new Error((data && data.detail) || fallback);
    }
    return data;
}

// ---------- small building blocks ----------

const words = v => v ? v.charAt(0) + v.slice(1).toLowerCase().replaceAll('_', ' ') : '';
const badge = v => h('span', { class: 'badge ' + v }, words(v));
const money = v => 'R ' + Number(v).toLocaleString('en-ZA', { minimumFractionDigits: 2 });
const when = v => new Date(v).toLocaleString('en-ZA', { dateStyle: 'medium', timeStyle: 'short' });
const card = (title, ...content) => h('section', {}, title && h('h2', {}, title), ...content);
const facts = pairs => h('dl', {}, pairs.map(([k, v]) => [h('dt', {}, k), h('dd', {}, v)]));

function table(headings, rows, empty) {
    if (!rows.length) return h('p', { class: 'muted' }, empty);
    return h('div', { class: 'scroll' }, h('table', {},
        h('thead', {}, h('tr', {}, headings.map(t => h('th', {}, t)))),
        h('tbody', {}, rows.map(cells => h('tr', {}, cells.map(c => h('td', {}, c)))))));
}

const input = (label, name, type = 'text', extra = {}) =>
    h('label', {}, label, h('input', { name, type, required: true, ...extra }));
const area = (label, name, max) =>
    h('label', {}, label, h('textarea', { name, required: true, maxlength: max }));
const select = (label, name, options) =>
    h('label', {}, label, h('select', { name, required: true },
        options.map(([value, text]) => h('option', { value }, text))));

/** A form that reports errors and cannot be submitted twice while it is running. */
function form(button, fields, action, attrs = {}) {
    const submit = h('button', { type: 'submit' }, button);
    return h('form', {
        ...attrs,
        onsubmit: async e => {
            e.preventDefault();
            submit.disabled = true;
            say('');
            try {
                const data = new FormData(e.target);
                await action(Object.fromEntries(data), data, e.target);
            } catch (err) {
                say(err.message, true);
            } finally {
                submit.disabled = false;
            }
        }
    }, fields, submit);
}

function pager(data, go) {
    if (data.totalPages < 2) return null;
    return h('p', {},
        h('button', { type: 'button', disabled: data.page === 0, onclick: () => go(data.page - 1) }, 'Previous'),
        ' Page ' + (data.page + 1) + ' of ' + data.totalPages + ' ',
        h('button', { type: 'button', disabled: data.page + 1 >= data.totalPages, onclick: () => go(data.page + 1) }, 'Next'));
}

async function refresh(message) {
    await render();
    say(message);
}

// ---------- screens ----------

function signIn() {
    return [
        h('h1', {}, 'Sign in'),
        card(null, form('Sign in', [input('Email', 'email', 'email'), input('Password', 'password', 'password')],
            async (v) => {
                await api('/auth/login', 'POST', new URLSearchParams(v));
                me = await api('/auth/me');
                location.hash = '#/';
                await render();
            })),
        card('New customer? Create an account', form('Create account', [
            input('Full name', 'name', 'text', { maxlength: 120 }),
            input('Email', 'email', 'email'),
            input('Password (at least 10 characters)', 'password', 'password', { minlength: 10, maxlength: 64 })
        ], async (v, _, el) => {
            await api('/auth/register', 'POST', v);
            el.reset();
            say('Account created. You can sign in now.');
        }))
    ];
}

function claimRows(items, staff) {
    return items.map(c => [
        h('a', { href: '#/claim/' + c.id }, c.reference), words(c.type), money(c.amount), badge(c.status),
        when(c.submittedAt), ...(staff ? [c.officer || 'Unassigned'] : [])
    ]);
}

async function customerHome(page = 0) {
    const [policies, claims] = await Promise.all([api('/policies/me'), api('/claims/me?page=' + page)]);
    const types = {
        MOTOR: ['MOTOR_ACCIDENT', 'MOTOR_THEFT'],
        HOME: ['PROPERTY_DAMAGE', 'HOME_THEFT'],
        TRAVEL: ['BAGGAGE_LOSS', 'TRIP_CANCELLATION']
    };
    const active = policies.filter(p => p.status === 'ACTIVE');
    let claimForm = h('p', { class: 'muted' }, 'You have no active policy. Please contact your insurer.');
    if (active.length) {
        const typeSelect = h('select', { name: 'type', required: true });
        const fill = id => typeSelect.replaceChildren(
            ...types[active.find(p => String(p.id) === String(id)).type].map(t => h('option', { value: t }, words(t))));
        const policySelect = h('select', { name: 'policyId', required: true, onchange: e => fill(e.target.value) },
            active.map(p => h('option', { value: p.id }, p.policyNumber + ' (' + words(p.type) + ')')));
        fill(active[0].id);
        claimForm = form('Submit claim', [
            h('label', {}, 'Policy', policySelect),
            h('label', {}, 'What happened', typeSelect),
            input('Incident date', 'incidentDate', 'date'),
            area('Description', 'description', 2000),
            input('Amount claimed (R)', 'amount', 'number', { min: '0.01', step: '0.01' })
        ], async v => {
            const created = await api('/claims', 'POST', v);
            location.hash = '#/claim/' + created.claim.id;
            await refresh('Claim ' + created.claim.reference + ' submitted. Add your supporting documents below.');
        });
    }
    return [
        h('h1', {}, 'Your claims'),
        card(null, table(['Reference', 'Type', 'Amount', 'Status', 'Submitted'], claimRows(claims.items),
            'You have not submitted any claims yet.'),
            pager(claims, async p => main.replaceChildren(...await customerHome(p)))),
        card('Make a claim', claimForm),
        card('Your policies', table(['Number', 'Type', 'Cover period', 'Limit', 'Status'], policies.map(p =>
            [p.policyNumber, words(p.type), p.startDate + ' to ' + p.endDate, money(p.coverageLimit), words(p.status)]),
            'No policies are linked to your account yet.'))
    ];
}

function documentsCard(claimId, documents, staff, open) {
    const rows = documents.map(d => [
        h('a', { href: '/api/claims/' + claimId + '/documents/' + d.id }, d.name),
        words(d.category), badge(d.reviewStatus), when(d.uploadedAt),
        ...(staff && open ? [h('div', { class: 'row' }, ['ACCEPTED', 'REJECTED'].map(status =>
            h('button', {
                type: 'button',
                onclick: async () => {
                    try {
                        await api(`/staff/claims/${claimId}/documents/${d.id}`, 'PATCH', { status });
                        await refresh('Document marked ' + words(status).toLowerCase() + '.');
                    } catch (e) { say(e.message, true); }
                }
            }, status === 'ACCEPTED' ? 'Accept' : 'Reject')))] : [])
    ]);
    const headings = ['File', 'Category', 'Review', 'Uploaded', ...(staff && open ? ['Action'] : [])];
    return card('Documents', table(headings, rows, 'No documents yet.'), open && form('Upload document', [
        select('Category', 'category', ['PHOTO', 'POLICE_REPORT', 'INVOICE', 'OTHER'].map(c => [c, words(c)])),
        input('File (PDF, PNG or JPEG, up to 5 MB)', 'file', 'file', { accept: '.pdf,.png,.jpg,.jpeg' })
    ], async (_, data) => {
        await api(`/claims/${claimId}/documents`, 'POST', data);
        await refresh('Document uploaded.');
    }));
}

const isOpen = status => !['APPROVED', 'REJECTED', 'CLOSED'].includes(status);

async function customerClaim(id) {
    const d = await api('/claims/' + id);
    const c = d.claim;
    return [
        h('h1', {}, c.reference + ' ', badge(c.status)),
        c.status === 'MORE_INFO_REQUIRED' && card('We need more information',
            h('p', {}, d.history.filter(x => x.status === 'MORE_INFO_REQUIRED').at(-1)?.reason || ''),
            h('p', { class: 'muted' }, 'Upload any documents first, then send your reply.'),
            form('Send reply', [area('Your reply', 'message', 1000)], async v => {
                await api(`/claims/${id}/reply`, 'POST', v);
                await refresh('Reply sent.');
            })),
        card('Details', facts([['Policy', d.policyNumber], ['Type', words(c.type)], ['Incident date', c.incidentDate],
            ['Amount claimed', money(c.amount)], ['Description', d.description]])),
        documentsCard(id, d.documents, false, isOpen(c.status)),
        card('Progress', table(['When', 'Status', 'Message'],
            d.history.map(x => [when(x.at), badge(x.status), x.reason || '']), ''))
    ];
}

async function queue(status = '', reference = '', page = 0) {
    const q = new URLSearchParams({ reference, page });
    if (status) q.set('status', status);
    const data = await api('/staff/claims?' + q);
    const statuses = ['SUBMITTED', 'UNDER_REVIEW', 'MORE_INFO_REQUIRED', 'ESCALATED', 'APPROVED', 'REJECTED', 'CLOSED'];
    const filter = form('Search', [
        select('Status', 'status', [['', 'All'], ...statuses.map(s => [s, words(s)])]),
        input('Reference', 'reference', 'search', { required: false, value: reference })
    ], async v => main.replaceChildren(...await queue(v.status, v.reference)), { class: 'row' });
    filter.querySelector('select').required = false;
    filter.querySelector('select').value = status;
    return [
        h('h1', {}, me.role === 'MANAGER' ? 'All claims' : 'My assigned claims'),
        card(null, filter,
            table(['Reference', 'Type', 'Amount', 'Status', 'Submitted', 'Officer'], claimRows(data.items, true),
                'No claims match.'),
            pager(data, async p => main.replaceChildren(...await queue(status, reference, p))))
    ];
}

function riskCard(id, assessments, open) {
    const latest = assessments[0];
    return card('Risk indicators',
        h('p', { class: 'muted' }, 'Decision support only. A score is not proof or a probability of fraud. ' +
            'Weigh all the evidence before deciding.'),
        latest ? [
            h('p', {}, h('strong', {}, 'Score ' + latest.score + ' of 100 '), badge(latest.level),
                h('span', { class: 'muted' }, ` rules ${latest.rulesetVersion}, ${when(latest.assessedAt)}`)),
            table(['Rule', 'Result', 'Points', 'Why'], latest.rules.map(r =>
                [words(r.code), words(r.outcome), r.points, r.explanation]), ''),
            assessments.length > 1 && h('p', { class: 'muted' }, 'Earlier assessments: ' +
                assessments.slice(1).map(a => `${a.score} on ${when(a.assessedAt)}`).join('; '))
        ] : h('p', {}, 'Not assessed yet.'),
        open && form('Run assessment again', [], async () => {
            await api(`/staff/claims/${id}/assess-risk`, 'POST');
            await refresh('Assessment updated.');
        }));
}

async function staffClaim(id) {
    const d = await api('/staff/claims/' + id);
    const c = d.claim;
    const open = isOpen(c.status);
    let assign = null;
    if (me.role === 'MANAGER' && open) {
        const officers = await api('/staff/officers');
        assign = card('Assignment', officers.length
            ? form(c.officer ? 'Reassign' : 'Assign', [select('Officer', 'officerId', officers.map(o => [o.id, o.email]))],
                async v => {
                    await api(`/staff/claims/${id}/assign`, 'PATCH', v);
                    await refresh('Claim assigned.');
                })
            : h('p', {}, 'There are no active officers.'));
    }
    return [
        h('h1', {}, c.reference + ' ', badge(c.status)),
        card('Claim', facts([['Customer', `${d.customer.name} (${d.customer.email})`],
            ['Policy', `${d.policy.policyNumber}, ${words(d.policy.status)}, ${d.policy.startDate} to ${d.policy.endDate}`],
            ['Coverage limit', money(d.policy.coverageLimit)], ['Type', words(c.type)], ['Incident date', c.incidentDate],
            ['Amount claimed', money(c.amount)], ['Officer', c.officer || 'Unassigned'], ['Description', d.description]])),
        assign,
        riskCard(id, d.assessments, open),
        documentsCard(id, d.documents, true, open),
        d.allowedTargets.length > 0 && card('Record a decision or status change', form('Save', [
            select('Move to', 'target', d.allowedTargets.map(s => [s, words(s)])),
            area('Reason (the customer sees it for approval, rejection and information requests)', 'reason', 1000)
        ], async v => {
            await api(`/staff/claims/${id}/decision`, 'POST', v);
            await refresh('Saved.');
        })),
        card('Investigation notes (staff only)',
            table(['When', 'Author', 'Note'], d.notes.map(n => [when(n.at), n.author, n.note]), 'No notes yet.'),
            form('Add note', [area('Note', 'note', 2000)], async v => {
                await api(`/staff/claims/${id}/notes`, 'POST', v);
                await refresh('Note added.');
            })),
        card('History', table(['When', 'Status', 'By', 'Reason'],
            d.history.map(x => [when(x.at), badge(x.status), x.by, x.reason]), ''))
    ];
}

async function dashboard() {
    const d = await api('/staff/dashboard');
    const stat = (label, value) => h('section', {}, h('span', { class: 'muted' }, label), h('strong', {}, value));
    return [
        h('h1', {}, 'Dashboard'),
        h('div', { class: 'stats' },
            stat('Claims', d.totalClaims), stat('Total requested', money(d.totalRequested)),
            stat('Average days to decision', d.averageDaysToDecision == null ? 'No decisions' : d.averageDaysToDecision.toFixed(1))),
        card('Claims by status', table(['Status', 'Claims'],
            Object.entries(d.byStatus).map(([k, v]) => [badge(k), v]), 'No claims yet.')),
        card('Latest risk band per claim', table(['Band', 'Claims'],
            Object.entries(d.byRiskLevel).map(([k, v]) => [badge(k), v]), 'No assessments yet.'))
    ];
}

async function records(page = 0, customerId = null) {
    const customers = await api('/staff/records/customers?page=' + page);
    const policies = customerId ? await api(`/staff/records/customers/${customerId}/policies`) : null;
    const show = async (p, c) => main.replaceChildren(...await records(p, c));
    const selected = customers.items.find(c => c.id === customerId);
    return [
        h('h1', {}, 'Customers and policies'),
        card('Customers', table(['Name', 'Email', ''], customers.items.map(c =>
            [c.name, c.email, h('button', { type: 'button', onclick: () => show(page, c.id) }, 'Manage')]),
            'No customers yet.'), pager(customers, p => show(p, null))),
        selected && card('Contact details for ' + selected.name, form('Save details', [
            input('Full name', 'name', 'text', { maxlength: 120, value: selected.name }),
            input('Contact email', 'email', 'email', { value: selected.email }),
            input('Phone', 'phone', 'tel', { required: false, maxlength: 30, value: selected.phone || '' })
        ], async v => {
            await api('/staff/records/customers/' + selected.id, 'PATCH', v);
            await show(page, selected.id);
            say('Details saved.');
        })),
        selected && card('Policies for ' + selected.name,
            table(['Number', 'Type', 'Cover period', 'Limit', 'Status'], policies.map(p => {
                const change = h('select', {
                    'aria-label': 'Status of ' + p.policyNumber,
                    onchange: async e => {
                        try {
                            await api('/staff/records/policies/' + p.id, 'PATCH', { status: e.target.value });
                            say('Policy status updated.');
                        } catch (err) { say(err.message, true); }
                    }
                }, ['ACTIVE', 'LAPSED', 'CANCELLED'].map(s => h('option', { value: s, selected: s === p.status }, words(s))));
                return [p.policyNumber, words(p.type), p.startDate + ' to ' + p.endDate, money(p.coverageLimit), change];
            }), 'No policies yet.'),
            h('h2', {}, 'Add a policy'),
            form('Add policy', [
                input('Policy number', 'policyNumber', 'text', { maxlength: 30 }),
                select('Type', 'type', ['MOTOR', 'HOME', 'TRAVEL'].map(t => [t, words(t)])),
                input('Start date', 'startDate', 'date'), input('End date', 'endDate', 'date'),
                input('Coverage limit (R)', 'coverageLimit', 'number', { min: '0.01', step: '0.01' })
            ], async v => {
                await api('/staff/records/policies', 'POST', { ...v, customerId });
                await show(page, customerId);
                say('Policy added.');
            })),
        card('Add a customer', form('Add customer', [
            input('Full name', 'name', 'text', { maxlength: 120 }), input('Email', 'email', 'email')
        ], async v => {
            await api('/staff/records/customers', 'POST', v);
            await show(page, customerId);
            say('Customer added. This profile has no login.');
        }))
    ];
}

async function staffAccounts() {
    const staff = await api('/admin/staff');
    const roles = ['OFFICER', 'MANAGER', 'ADMIN'];
    return [
        h('h1', {}, 'Staff accounts'),
        card(null, table(['Email', 'Role', 'Access'], staff.map(u => {
            const save = async change => {
                try {
                    await api('/admin/staff/' + u.id, 'PATCH', { role: u.role, enabled: u.enabled, ...change });
                    await refresh('Account updated.');
                } catch (e) { await refresh(); say(e.message, true); }
            };
            return [u.email,
                h('select', { 'aria-label': 'Role of ' + u.email, disabled: u.id === me.userId, onchange: e => save({ role: e.target.value }) },
                    roles.map(r => h('option', { value: r, selected: r === u.role }, words(r)))),
                h('button', { type: 'button', disabled: u.id === me.userId, onclick: () => save({ enabled: !u.enabled }) },
                    u.enabled ? 'Disable' : 'Enable')];
        }), '')),
        card('Add a staff member', form('Add', [
            input('Email', 'email', 'email'),
            input('Temporary password', 'password', 'password', { minlength: 10, maxlength: 64 }),
            select('Role', 'role', roles.map(r => [r, words(r)]))
        ], async v => {
            await api('/admin/staff', 'POST', v);
            await refresh('Staff account created.');
        }))
    ];
}

// ---------- routing ----------

function navigation() {
    const nav = document.getElementById('nav');
    if (!me) { nav.replaceChildren(); return; }
    const links = {
        CUSTOMER: [['#/', 'Claims']],
        OFFICER: [['#/', 'Queue']],
        MANAGER: [['#/', 'Queue'], ['#/dashboard', 'Dashboard'], ['#/records', 'Customers']],
        ADMIN: [['#/', 'Staff'], ['#/records', 'Customers']]
    }[me.role];
    nav.replaceChildren(...links.map(([href, text]) => h('a', { href }, text)),
        h('button', {
            type: 'button',
            onclick: async () => {
                await api('/auth/logout', 'POST');
                me = null;
                location.hash = '#/';
                await render();
            }
        }, 'Sign out ' + me.name));
}

let renderCount = 0;

async function render() {
    const run = ++renderCount;
    navigation();
    let view;
    try {
        const claim = location.hash.match(/^#\/claim\/(\d+)$/);
        if (!me) view = signIn();
        else if (claim) view = me.role === 'CUSTOMER' ? await customerClaim(claim[1]) : await staffClaim(claim[1]);
        else if (me.role === 'CUSTOMER') view = await customerHome();
        else if (location.hash === '#/records' && me.role !== 'OFFICER') view = await records();
        else if (me.role === 'ADMIN') view = await staffAccounts();
        else if (location.hash === '#/dashboard' && me.role === 'MANAGER') view = await dashboard();
        else view = await queue();
    } catch (e) {
        say(e.message, true);
        view = [h('p', {}, h('a', { href: '#/' }, 'Back to the start'))];
    }
    if (run === renderCount) main.replaceChildren(...view.filter(Boolean));
}

window.addEventListener('hashchange', () => { say(''); render(); });

(async () => {
    try { me = await api('/auth/me'); } catch { me = null; }
    await render();
})();
