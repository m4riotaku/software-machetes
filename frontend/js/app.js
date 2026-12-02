/* =========================================
   IMSSDARM — Sistema de Gestión de Feligresía
   Application Logic
   ========================================= */

// ---- Page name to breadcrumb mapping ----
const pageTitles = {
  'dashboard': { title: 'Dashboard', breadcrumb: ['Dashboard'] },
  'perfil': { title: 'Mi Perfil', breadcrumb: ['Mi Perfil'] },
  'usuarios': { title: 'Gestión de Usuarios', breadcrumb: ['Seguridad', 'Gestión de Usuarios'] },
  'perfiles': { title: 'Perfiles y Permisos', breadcrumb: ['Seguridad', 'Perfiles y Permisos'] },
  'acceso-jerarquico': { title: 'Acceso Jerárquico', breadcrumb: ['Seguridad', 'Acceso Jerárquico'] },
  'estructura': { title: 'Estructura Organizacional', breadcrumb: ['Mantenimiento', 'Estructura Organizacional'] },
  'iglesias': { title: 'Iglesias', breadcrumb: ['Mantenimiento', 'Iglesias'] },
  'pastores': { title: 'Pastores y Ancianos', breadcrumb: ['Mantenimiento', 'Pastores y Ancianos'] },
  'cargos': { title: 'Cargos', breadcrumb: ['Mantenimiento', 'Cargos'] },
  'instituciones': { title: 'Instituciones y Propiedades', breadcrumb: ['Mantenimiento', 'Instituciones y Propiedades'] },
  'idiomas': { title: 'Idiomas', breadcrumb: ['Mantenimiento', 'Idiomas'] },
  'feligreses': { title: 'Feligreses', breadcrumb: ['Gestión de Iglesias', 'Feligreses'] },
  'ficha-feligres': { title: 'Ficha del Asociado', breadcrumb: ['Gestión de Iglesias', 'Feligreses', 'Ficha del Asociado'] },
  'traslados': { title: 'Traslados', breadcrumb: ['Gestión de Iglesias', 'Traslados'] },
  'traslados-pendientes': { title: 'Traslados Pendientes', breadcrumb: ['Gestión de Iglesias', 'Traslados Pendientes'] },
  'baja-iglesia': { title: 'Baja de Iglesia', breadcrumb: ['Gestión de Iglesias', 'Baja de Iglesia'] },
  'actividad-misionera': { title: 'Actividad Misionera', breadcrumb: ['Gestión de Iglesias', 'Actividad Misionera'] },
  'elecciones': { title: 'Elección de Oficiales', breadcrumb: ['Gestión de Iglesias', 'Elección de Oficiales'] },
  'diezmos': { title: 'Diezmos y Aportes', breadcrumb: ['Gestión de Iglesias', 'Diezmos y Aportes'] },
  'importar': { title: 'Importar Datos', breadcrumb: ['Gestión de Iglesias', 'Importar Datos'] },
  'reportes': { title: 'Panel de Reportes', breadcrumb: ['Reportes', 'Panel de Reportes'] },
  'reporte-feligresia': { title: 'Reporte de Feligresía', breadcrumb: ['Reportes', 'Reporte de Feligresía'] },
  'reporte-misionero': { title: 'Actividad Misionera', breadcrumb: ['Reportes', 'Actividad Misionera'] },
  'reporte-oficiales': { title: 'Reporte de Oficiales', breadcrumb: ['Reportes', 'Reporte de Oficiales'] },
};

// ---- Login ----
function handleLogin(e) {
  e.preventDefault();
  const user = document.getElementById('loginUser').value;
  const pass = document.getElementById('loginPass').value;
  const errorEl = document.getElementById('loginError');

  if (user === 'admin' && pass === 'admin') {
    errorEl.classList.remove('show');
    document.getElementById('loginScreen').style.display = 'none';
    document.getElementById('appLayout').classList.add('active');
    showToast('Bienvenido, Kevin Rodríguez', 'success');
  } else {
    errorEl.classList.add('show');
  }
  return false;
}

function handleLogout() {
  document.getElementById('appLayout').classList.remove('active');
  document.getElementById('loginScreen').style.display = '';
  document.getElementById('loginUser').value = 'admin';
  document.getElementById('loginPass').value = 'admin';
}

// ---- Navigation ----
function navigateTo(page) {
  // Hide all page sections
  document.querySelectorAll('.page-section').forEach(s => s.classList.remove('active'));

  // Show target section
  const target = document.getElementById('page-' + page);
  if (target) {
    target.classList.add('active');
  }

  // Update sidebar active state
  document.querySelectorAll('.nav-item').forEach(item => item.classList.remove('active'));
  const navItem = document.querySelector(`.nav-item[data-page="${page}"]`);
  if (navItem) {
    navItem.classList.add('active');
  }

  // Update breadcrumb
  updateBreadcrumb(page);

  // Update document title
  const pageInfo = pageTitles[page];
  if (pageInfo) {
    document.title = `${pageInfo.title} — IMSSDARM`;
  }

  // Close sidebar on mobile
  if (window.innerWidth <= 768) {
    document.getElementById('sidebar').classList.remove('open');
  }

  // Scroll to top
  document.querySelector('.page-content').scrollTop = 0;
  window.scrollTo(0, 0);
}

function updateBreadcrumb(page) {
  const breadcrumbEl = document.getElementById('breadcrumb');
  const pageInfo = pageTitles[page];
  if (!pageInfo) return;

  let html = '<span><i class="fa-solid fa-house" style="font-size:.8rem;"></i></span>';
  pageInfo.breadcrumb.forEach((crumb, index) => {
    html += '<span class="sep">›</span>';
    if (index === pageInfo.breadcrumb.length - 1) {
      html += `<span class="current">${crumb}</span>`;
    } else {
      html += `<span>${crumb}</span>`;
    }
  });
  breadcrumbEl.innerHTML = html;
}

// ---- Sidebar click handlers ----
document.addEventListener('DOMContentLoaded', () => {
  // Nav item clicks
  document.querySelectorAll('.nav-item[data-page]').forEach(item => {
    item.addEventListener('click', () => {
      const page = item.getAttribute('data-page');
      navigateTo(page);
    });
  });

  // Tree toggle clicks
  document.querySelectorAll('.tree-toggle').forEach(toggle => {
    toggle.addEventListener('click', (e) => {
      e.stopPropagation();
      toggle.classList.toggle('open');
      const children = toggle.closest('.tree-node').querySelector('.tree-children');
      if (children) {
        children.style.display = children.style.display === 'none' ? '' : 'none';
      }
    });
  });
});

// ---- Sidebar Toggle (Mobile) ----
function toggleSidebar() {
  document.getElementById('sidebar').classList.toggle('open');
}

// ---- Tabs ----
function switchTab(event, tabId) {
  // Deactivate siblings
  const tabContainer = event.target.closest('.tabs') || event.target.parentElement;
  tabContainer.querySelectorAll('.tab-btn').forEach(btn => btn.classList.remove('active'));
  event.target.classList.add('active');

  // Find the parent that contains both the tabs and tab-content elements
  const parent = tabContainer.closest('.page-section') || tabContainer.closest('.card') || tabContainer.parentElement;
  parent.querySelectorAll(':scope > .tab-content, :scope > div > .tab-content').forEach(content => {
    content.classList.remove('active');
  });

  // Also search more broadly
  const allTabContents = document.querySelectorAll(`#${tabId}`);
  allTabContents.forEach(tc => {
    // First hide all siblings
    const tcParent = tc.parentElement;
    tcParent.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));
    tc.classList.add('active');
  });
}

function switchSubTab(event, subTabId) {
  const tabContainer = event.target.closest('.tabs');
  tabContainer.querySelectorAll('.tab-btn').forEach(btn => btn.classList.remove('active'));
  event.target.classList.add('active');

  const parent = tabContainer.parentElement;
  parent.querySelectorAll('.tab-content').forEach(content => {
    content.classList.remove('active');
  });

  const target = document.getElementById(subTabId);
  if (target) target.classList.add('active');
}

// ---- Modals ----
function openModal(modalId) {
  const modal = document.getElementById(modalId);
  if (modal) {
    modal.classList.add('active');
    document.body.style.overflow = 'hidden';
  }
}

function closeModal(modalId) {
  const modal = document.getElementById(modalId);
  if (modal) {
    modal.classList.remove('active');
    document.body.style.overflow = '';
  }
}

// Close modal on overlay click
document.addEventListener('click', (e) => {
  if (e.target.classList.contains('modal-overlay')) {
    e.target.classList.remove('active');
    document.body.style.overflow = '';
  }
});

// Close modal on Escape key
document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') {
    document.querySelectorAll('.modal-overlay.active').forEach(modal => {
      modal.classList.remove('active');
    });
    document.body.style.overflow = '';
  }
});

// ---- Toast Notifications ----
function showToast(message, type = 'info') {
  const container = document.getElementById('toastContainer');
  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;

  const icons = {
    success: '<i class="fa-solid fa-circle-check"></i>',
    error: '<i class="fa-solid fa-circle-xmark"></i>',
    info: '<i class="fa-solid fa-circle-info"></i>'
  };

  toast.innerHTML = `<span>${icons[type] || '<i class="fa-solid fa-circle-info"></i>'}</span> ${message}`;
  container.appendChild(toast);

  // Auto-remove after 4 seconds
  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateX(60px)';
    toast.style.transition = 'all .3s ease';
    setTimeout(() => toast.remove(), 300);
  }, 4000);
}

// ---- Animate bars on dashboard load ----
function animateBars() {
  const bars = document.querySelectorAll('#page-dashboard .bar');
  bars.forEach(bar => {
    const targetHeight = bar.style.height;
    bar.style.height = '0%';
    setTimeout(() => {
      bar.style.height = targetHeight;
    }, 100);
  });
}

// Run bar animation when dashboard becomes visible
const observer = new MutationObserver((mutations) => {
  mutations.forEach((mutation) => {
    if (mutation.target.id === 'page-dashboard' && mutation.target.classList.contains('active')) {
      animateBars();
    }
  });
});

document.addEventListener('DOMContentLoaded', () => {
  const dashboard = document.getElementById('page-dashboard');
  if (dashboard) {
    observer.observe(dashboard, { attributes: true, attributeFilter: ['class'] });
  }
});

// ---- Import dropzone interaction ----
document.addEventListener('DOMContentLoaded', () => {
  const dropzone = document.querySelector('.import-dropzone');
  if (dropzone) {
    dropzone.addEventListener('click', () => {
      const input = document.createElement('input');
      input.type = 'file';
      input.accept = '.xlsx,.xls';
      input.addEventListener('change', () => {
        if (input.files.length > 0) {
          const preview = document.getElementById('importPreview');
          if (preview) {
            preview.style.display = 'block';
          }
          dropzone.innerHTML = `
            <div class="drop-icon"><i class="fa-solid fa-file-excel" style="color: var(--success); font-size: 2.5rem;"></i></div>
            <h4>${input.files[0].name}</h4>
            <p>Archivo cargado — Haga clic para cambiar</p>
          `;
          showToast('Archivo cargado. Revise la vista previa antes de importar.', 'info');
        }
      });
      input.click();
    });

    // Drag and drop
    dropzone.addEventListener('dragover', (e) => {
      e.preventDefault();
      dropzone.style.borderColor = 'var(--accent-blue)';
      dropzone.style.background = 'var(--info-bg)';
    });

    dropzone.addEventListener('dragleave', () => {
      dropzone.style.borderColor = '';
      dropzone.style.background = '';
    });

    dropzone.addEventListener('drop', (e) => {
      e.preventDefault();
      dropzone.style.borderColor = '';
      dropzone.style.background = '';
      showToast('Archivo cargado correctamente', 'info');
    });
  }
});

// ---- Select all checkboxes in tables ----
document.addEventListener('DOMContentLoaded', () => {
  document.querySelectorAll('thead input[type="checkbox"]').forEach(headerCheckbox => {
    headerCheckbox.addEventListener('change', () => {
      const table = headerCheckbox.closest('table');
      const bodyCheckboxes = table.querySelectorAll('tbody input[type="checkbox"]');
      bodyCheckboxes.forEach(cb => cb.checked = headerCheckbox.checked);
    });
  });
});

// ---- Keyboard shortcut for global search ----
document.addEventListener('keydown', (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key === 'k') {
    e.preventDefault();
    const searchInput = document.querySelector('.header-search input');
    if (searchInput) searchInput.focus();
  }
});
