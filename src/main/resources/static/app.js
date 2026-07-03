const API_BASE = '/api/products';

// --- Utilitários de UI ---

function showToast(message, type = 'info') {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    
    // Cores baseadas no tipo
    const colors = {
        success: 'bg-green-500/20 border-green-500/50 text-green-300',
        error: 'bg-red-500/20 border-red-500/50 text-red-300',
        info: 'bg-blue-500/20 border-blue-500/50 text-blue-300'
    };
    
    toast.className = `glass-panel px-4 py-3 rounded-lg border flex items-center gap-3 toast-enter ${colors[type]}`;
    
    const icons = {
        success: '<i class="fa-solid fa-check-circle"></i>',
        error: '<i class="fa-solid fa-circle-exclamation"></i>',
        info: '<i class="fa-solid fa-info-circle"></i>'
    };

    toast.innerHTML = `${icons[type]} <span>${message}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.classList.replace('toast-enter', 'toast-exit');
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

function updatePerformance(timeMs) {
    const display = document.getElementById('latencyDisplay');
    
    // Animação dos números
    const start = parseInt(display.innerText);
    const end = Math.round(timeMs);
    const duration = 500;
    const startTime = performance.now();
    
    function animate(currentTime) {
        const elapsed = currentTime - startTime;
        const progress = Math.min(elapsed / duration, 1);
        
        display.innerText = Math.round(start + (end - start) * progress);
        
        if (progress < 1) {
            requestAnimationFrame(animate);
        }
    }
    requestAnimationFrame(animate);

    // Atualiza status do db
    const container = document.getElementById('dbStatusContainer');
    const icon = document.getElementById('dbStatusIcon');
    const title = document.getElementById('dbStatusTitle');
    const desc = document.getElementById('dbStatusDesc');
    
    // Lógica para ilustrar a performance no dashboard
    if (timeMs < 20) { 
        container.className = 'rounded-xl p-4 text-center border transition-all duration-300 bg-green-900/20 border-green-500/50';
        icon.innerHTML = '<i class="fa-solid fa-bolt text-green-400"></i>';
        title.className = 'font-semibold text-green-400';
        title.innerText = 'Leitura Rápida';
        desc.innerText = 'Resposta rápida do Cassandra';
    } else {
        container.className = 'rounded-xl p-4 text-center border transition-all duration-300 bg-blue-900/20 border-blue-500/50';
        icon.innerHTML = '<i class="fa-solid fa-database text-blue-400"></i>';
        title.className = 'font-semibold text-blue-400';
        title.innerText = 'Database Fetch';
        desc.innerText = 'Processado pelo Cassandra';
    }
}

// --- Funções da API ---

async function apiFetch(endpoint, options = {}) {
    const startTime = performance.now();
    try {
        const response = await fetch(API_BASE + endpoint, options);
        const endTime = performance.now();
        
        // Atualiza UI de latência
        updatePerformance(endTime - startTime);

        if (!response.ok) {
            if (response.status !== 204) {
                throw new Error(`Erro: ${response.status}`);
            }
        }
        
        // Retorna parse se houver conteúdo
        const contentType = response.headers.get("content-type");
        if (contentType && contentType.indexOf("application/json") !== -1) {
            return await response.json();
        }
        return null;
    } catch (error) {
        showToast(error.message, 'error');
        throw error;
    }
}

async function loadProducts() {
    try {
        const products = await apiFetch('');
        renderTable(products);
    } catch (e) {
        console.error(e);
    }
}

async function loadAvailableProducts() {
    try {
        const products = await apiFetch('/active');
        renderTable(products);
    } catch (e) {
        console.error(e);
    }
}

async function searchProducts() {
    const input = document.getElementById('searchInput').value.toLowerCase();
    if (!input) {
        return loadProducts();
    }
    try {
        const products = await apiFetch('');
        const filtered = products.filter(p => p.name && p.name.toLowerCase().includes(input));
        renderTable(filtered);
    } catch (e) {
        console.error(e);
    }
}

async function loadStats() {
    try {
        const availableProducts = await apiFetch('/active');
        if (!availableProducts) return;
        let totalValue = 0;
        availableProducts.forEach(p => {
            totalValue += (p.price * p.stockQuantity);
        });
        document.getElementById('statsCount').innerText = availableProducts.length;
        document.getElementById('statsValue').innerText = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(totalValue);
    } catch (e) {
        console.error(e);
    }
}



async function deleteProduct(id) {
    if(!confirm('Tem certeza que deseja excluir?')) return;
    
    try {
        await apiFetch(`/${id}`, { method: 'DELETE' });
        showToast('Produto excluído com sucesso.', 'success');
        loadProducts();
        loadStats();
    } catch (e) {
        console.error(e);
    }
}

async function updateStock(id) {
    const currentStock = prompt('Digite o novo estoque:');
    if (currentStock === null || currentStock.trim() === '') return;
    
    try {
        const product = await apiFetch(`/${id}`);
        if(product) {
            product.stockQuantity = parseInt(currentStock);
            await apiFetch(`/${id}`, { 
                method: 'PUT', 
                headers: { 'Content-Type': 'application/json' }, 
                body: JSON.stringify(product) 
            });
            showToast('Estoque atualizado com sucesso.', 'success');
            loadProducts();
            loadStats();
        }
    } catch (e) {
        console.error(e);
    }
}

// --- Funções de Renderização e Modal ---

function renderTable(products) {
    const tbody = document.getElementById('productsTableBody');
    tbody.innerHTML = '';

    if (!products || products.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" class="text-center py-8 text-gray-500">Nenhum produto encontrado</td></tr>';
        return;
    }

    products.forEach(p => {
        const priceFmt = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(p.price);
        
        const tr = document.createElement('tr');
        tr.className = 'border-b border-white/5 hover:bg-white/5 transition-colors group';
        tr.innerHTML = `
            <td class="py-4 px-4 text-gray-400">#${p.id ? p.id.substring(0,8) + '...' : '...'}</td>
            <td class="py-4 px-4 font-medium">${p.name}</td>
            <td class="py-4 px-4 text-blue-300">${priceFmt}</td>
            <td class="py-4 px-4">
                <span class="px-2 py-1 rounded-full text-xs ${p.stockQuantity > 0 ? 'bg-green-500/20 text-green-300' : 'bg-red-500/20 text-red-300'}">
                    ${p.stockQuantity} unid.
                </span>
            </td>
            <td class="py-4 px-4 text-right">
                <div class="opacity-0 group-hover:opacity-100 transition-opacity flex justify-end gap-2">
                    <button onclick="updateStock('${p.id}')" class="p-2 text-gray-400 hover:text-blue-400 transition-colors" title="Atualizar Estoque">
                        <i class="fa-solid fa-boxes-stacked"></i>
                    </button>
                    <button onclick="openEditModal('${p.id}', '${p.name ? p.name.replace(/'/g, "\\'") : ''}', ${p.price}, ${p.stockQuantity})" class="p-2 text-gray-400 hover:text-yellow-400 transition-colors" title="Editar Completo">
                        <i class="fa-solid fa-pen"></i>
                    </button>
                    <button onclick="deleteProduct('${p.id}')" class="p-2 text-gray-400 hover:text-red-400 transition-colors" title="Excluir">
                        <i class="fa-solid fa-trash"></i>
                    </button>
                </div>
            </td>
        `;
        tbody.appendChild(tr);
    });
}

const modal = document.getElementById('productModal');
const modalContent = document.getElementById('modalContent');
const form = document.getElementById('productForm');

function openCreateModal() {
    document.getElementById('modalTitle').innerText = 'Novo Produto';
    form.reset();
    document.getElementById('formId').value = '';
    
    modal.classList.remove('hidden');
    // Força reflow para animação rodar
    void modal.offsetWidth;
    modal.classList.remove('opacity-0');
    modalContent.classList.remove('scale-95');
}

function openEditModal(id, name, price, stockQuantity) {
    document.getElementById('modalTitle').innerText = 'Editar Produto';
    document.getElementById('formId').value = id;
    document.getElementById('formName').value = name;
    document.getElementById('formPrice').value = price;
    document.getElementById('formStock').value = stockQuantity;
    
    modal.classList.remove('hidden');
    void modal.offsetWidth;
    modal.classList.remove('opacity-0');
    modalContent.classList.remove('scale-95');
}

function closeModal() {
    modal.classList.add('opacity-0');
    modalContent.classList.add('scale-95');
    setTimeout(() => {
        modal.classList.add('hidden');
    }, 300);
}

async function saveProduct(e) {
    e.preventDefault();
    
    const id = document.getElementById('formId').value;
    const isEdit = !!id;
    
    const payload = {
        name: document.getElementById('formName').value,
        price: parseFloat(document.getElementById('formPrice').value),
        stockQuantity: parseInt(document.getElementById('formStock').value),
        category: 'Geral',
        active: true
    };

    if (isEdit) {
        payload.id = id;
        try {
            const product = await apiFetch(`/${id}`);
            if(product) {
               payload.category = product.category;
               payload.active = product.active;
            }
        } catch(e) {}
    }

    try {
        const method = isEdit ? 'PUT' : 'POST';
        const endpoint = isEdit ? `/${id}` : '';
        
        await apiFetch(endpoint, {
            method: method,
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        
        showToast(`Produto ${isEdit ? 'atualizado' : 'criado'} com sucesso!`, 'success');
        closeModal();
        loadProducts();
        loadStats();
    } catch (err) {
        console.error(err);
    }
}

// Inicializa a página e stats
window.onload = () => {
    // Carrega estatísticas mas não preenche a tabela automaticamente para 
    // forçar o usuário a ver o primeiro carregamento (latência maior) ao clicar em Buscar
    loadStats();
};
