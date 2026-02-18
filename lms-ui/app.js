const modules = [
  {
    name: 'Ambientação e acesso',
    duration: '35 min',
    status: 'Concluído',
    description: 'Tour guiado da plataforma, trilhas e principais atalhos para estudar com menos cliques.'
  },
  {
    name: 'Leitura e interpretação',
    duration: '52 min',
    status: 'Em andamento',
    description: 'Estratégias de leitura ativa, identificação de argumentos e resolução de questões contextualizadas.'
  },
  {
    name: 'Matemática aplicada',
    duration: '65 min',
    status: 'Não iniciado',
    description: 'Revisão prática de porcentagem, razão, proporção e interpretação de gráficos em cenários reais.'
  },
  {
    name: 'Comunicação acadêmica',
    duration: '40 min',
    status: 'Não iniciado',
    description: 'Produção de textos, etiqueta digital, feedback e uso eficiente do fórum da turma.'
  },
  {
    name: 'Projeto final de nivelamento',
    duration: '90 min',
    status: 'Não iniciado',
    description: 'Atividade integradora com checklist de entrega e critérios de avaliação transparentes.'
  }
];

const stats = [
  ['Progresso total', '38%'],
  ['Tempo estudado', '2h 12min'],
  ['Sequência ativa', '4 dias'],
  ['Atividades pendentes', '7']
];

const timeline = [
  ['Hoje', 'Concluir módulo de leitura e responder quiz diagnóstico (10 questões).'],
  ['Amanhã', 'Assistir aula introdutória de matemática aplicada e baixar mapa mental.'],
  ['Quinta', 'Publicar participação no fórum com reflexão sobre desafios iniciais.'],
  ['Sexta', 'Enviar microprojeto de nivelamento e revisar feedback automático.']
];

const moduleList = document.getElementById('module-list');
const statsGrid = document.getElementById('stats-grid');
const timelineList = document.getElementById('timeline-list');
const searchInput = document.getElementById('module-search');
const feedback = document.getElementById('demo-feedback');
const selectedModuleStorageKey = 'lms-demo-selected-module';

function renderStats() {
  statsGrid.innerHTML = stats
    .map(([title, value]) => `<article class="stat-card"><h3>${title}</h3><strong>${value}</strong></article>`)
    .join('');
}

function renderTimeline() {
  timelineList.innerHTML = timeline
    .map(([day, text]) => `<li><strong>${day}</strong><p>${text}</p></li>`)
    .join('');
}

function selectModule(index) {
  const lesson = modules[index];
  if (!lesson) {
    return;
  }

  document.querySelectorAll('.menu__item').forEach((item) => item.classList.remove('active'));
  const active = document.querySelector(`[data-index="${index}"]`);
  if (active) {
    active.classList.add('active');
  }

  document.getElementById('lesson-title').textContent = lesson.name;
  document.getElementById('lesson-status').textContent = lesson.status;
  document.getElementById('lesson-description').textContent = lesson.description;
  document.getElementById('lesson-meta').textContent = `Duração estimada: ${lesson.duration} • Último acesso: hoje`;
  localStorage.setItem(selectedModuleStorageKey, String(index));
}

function renderModules(filter = '') {
  moduleList.innerHTML = '';

  const filteredModules = modules
    .map((item, index) => ({ ...item, index }))
    .filter((module) => module.name.toLowerCase().includes(filter.toLowerCase()));

  filteredModules.forEach((module) => {
    const li = document.createElement('li');
    li.className = 'menu__item';
    li.dataset.index = module.index;
    li.innerHTML = `<strong>${module.name}</strong><span>${module.duration} • ${module.status}</span>`;
    li.addEventListener('click', () => selectModule(module.index));
    moduleList.appendChild(li);
  });

  if (!filteredModules.length) {
    moduleList.innerHTML = '<li class="menu__item">Nenhum módulo encontrado.</li>';
  }
}

function loadDemo() {
  renderStats();
  renderTimeline();
  renderModules();

  const savedIndex = Number(localStorage.getItem(selectedModuleStorageKey));
  const defaultIndex = Number.isInteger(savedIndex) && savedIndex >= 0 ? savedIndex : 1;
  selectModule(defaultIndex);

  feedback.textContent = 'Demo carregado com sucesso. Você já pode navegar pelos módulos.';
}

loadDemo();

searchInput.addEventListener('input', (event) => {
  renderModules(event.target.value);
});

document.getElementById('toggle-density').addEventListener('click', () => {
  document.body.classList.toggle('compact');
});

document.getElementById('toggle-contrast').addEventListener('click', () => {
  document.body.classList.toggle('high-contrast');
});

document.getElementById('load-demo').addEventListener('click', loadDemo);
document.getElementById('continue-btn').addEventListener('click', () => {
  const savedIndex = Number(localStorage.getItem(selectedModuleStorageKey));
  selectModule(Number.isInteger(savedIndex) && savedIndex >= 0 ? savedIndex : 1);
  feedback.textContent = 'Retomamos sua última aula acessada no demo.';
});
