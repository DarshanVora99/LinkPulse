const byId = id => document.getElementById(id);
const search = byId('search');
const links = byId('links');
let page = 0;
let requestNumber = 0;

async function api(path, method = 'GET', body) {
  const options = {method, cache: 'no-store'};
  if (body) {
    options.headers = {'Content-Type': 'application/json'};
    options.body = JSON.stringify(body);
  }
  const response = await fetch('/api/links' + path, options);
  const data = await response.json();
  if (!response.ok) throw new Error(data.detail || 'Request failed. Please try again.');
  return data;
}

function notify(text, error = false) {
  byId('message').classList.toggle('error', error);
  byId('message').textContent = text;
}

byId('create').onsubmit = async event => {
  event.preventDefault();
  byId('error').textContent = '';
  byId('submit').disabled = true;
  try {
    const expiry = byId('expiry').value;
    const link = await api('', 'POST', {
      url: byId('url').value.trim(),
      alias: byId('alias').value.trim() || null,
      expiresAt: expiry ? new Date(expiry).toISOString() : null
    });
    byId('create').reset();
    search.value = '';
    page = 0;
    notify('Created /r/' + link.code + '. Your link is ready to copy.');
    await loadLinks();
    links.scrollIntoView({block: 'nearest'});
  } catch (error) {
    byId('error').textContent = error.message;
  } finally {
    byId('submit').disabled = false;
  }
};

function renderLink(link) {
  const row = byId('item').content.cloneNode(true);
  const anchor = row.querySelector('a');
  const badge = row.querySelector('.badge');
  const copy = row.querySelector('.copy');
  const toggle = row.querySelector('.toggle');
  const destination = row.querySelector('.destination');
  const expired = link.status === 'EXPIRED';
  const active = link.status === 'ACTIVE';

  anchor.textContent = link.shortUrl;
  if (active) anchor.href = link.shortUrl;
  badge.textContent = active ? 'Active' : expired ? 'Expired' : 'Paused';
  badge.classList.add(link.status);
  destination.textContent = link.url;
  destination.title = link.url;

  const clicks = link.clicks + (link.clicks === 1 ? ' click' : ' clicks');
  const date = link.expiresAt ? new Date(link.expiresAt).toLocaleString() : '';
  const expiry = date ? (expired ? 'Expired ' : 'Expires ') + date : 'No expiry';
  row.querySelector('.metrics').textContent = clicks + ' · ' + expiry;

  copy.hidden = !active;
  copy.onclick = async () => {
    try {
      await navigator.clipboard.writeText(link.shortUrl);
      notify('Copied /r/' + link.code + ' to the clipboard.');
    } catch {
      notify('Select the short URL and copy it manually.', true);
    }
  };
  toggle.hidden = expired;
  toggle.textContent = active ? 'Pause' : 'Resume';
  toggle.onclick = async () => {
    toggle.disabled = true;
    try {
      await api('/' + link.code, 'PATCH', {paused: active});
      notify('/r/' + link.code + (active ? ' paused.' : ' resumed.'));
    } catch (error) {
      notify(error.message, true);
    }
    await loadLinks();
    toggle.disabled = false;
  };
  return row;
}

async function loadLinks() {
  // Ignore older responses when a user types several search characters quickly.
  const current = ++requestNumber;
  const params = new URLSearchParams({q: search.value.trim(), page});
  try {
    const result = await api('?' + params);
    if (current !== requestNumber) return;
    links.replaceChildren(...result.items.map(renderLink));
    if (!result.items.length) {
      links.textContent = search.value ? 'No matching links.' : 'Your first short link will appear here.';
    }
    byId('total').textContent = result.total;
    document.querySelector('nav').hidden = result.pages < 2;
    byId('page').textContent = 'Page ' + (page + 1) + ' of ' + result.pages;
    byId('previous').disabled = page === 0;
    byId('next').disabled = page + 1 >= result.pages;
  } catch (error) {
    if (current === requestNumber) notify('Could not refresh links. ' + error.message, true);
  }
}

search.oninput = () => { page = 0; notify(''); loadLinks(); };
byId('previous').onclick = () => { page--; byId("previous").disabled = true; loadLinks(); };
byId('next').onclick = () => { page++; byId("next").disabled = true; loadLinks(); };
byId('refresh').onclick = () => { notify(''); loadLinks(); };
window.addEventListener('focus', loadLinks);
loadLinks();
