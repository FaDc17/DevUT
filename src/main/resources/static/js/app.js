document.addEventListener('DOMContentLoaded', () => {
  const csrfToken = () => {
    const cookie = document.cookie.split('; ').find(value => value.startsWith('XSRF-TOKEN='));
    return cookie ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length)) : '';
  };

  const jsonRequest = async (url, options = {}) => {
    const method = (options.method || 'GET').toUpperCase();
    const headers = new Headers(options.headers || {});
    if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
      const token = csrfToken();
      if (token) headers.set('X-XSRF-TOKEN', token);
    }
    const response = await fetch(url, { ...options, headers });
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      console.error('Error de API', response.status, body);
      throw new Error(body.error || 'No se pudo completar la operación.');
    }
    return response.status === 204 ? null : response.json();
  };

  const menu = document.getElementById('menuButton');
  const nav = document.getElementById('navLinks');
  menu?.addEventListener('click', () => nav?.classList.toggle('nav-open'));

  const password = document.getElementById('password');
  document.getElementById('togglePassword')?.addEventListener('click', () => {
    if (password) password.type = password.type === 'password' ? 'text' : 'password';
  });

  const updatePasswordRules = () => {
    if (!password) return;
    const value = password.value;
    const rules = {
      length: value.length >= 8,
      uppercase: /[A-Z]/.test(value),
      number: /\d/.test(value),
      symbol: /[^A-Za-z0-9]/.test(value)
    };
    document.querySelectorAll('.password-rule').forEach(rule => {
      rule.classList.toggle('valid', Boolean(rules[rule.dataset.rule]));
    });
  };
  password?.addEventListener('input', updatePasswordRules);
  updatePasswordRules();

  const galleryModal = document.getElementById('experienceGalleryModal');
  const galleryCurrentImage = galleryModal?.querySelector('[data-gallery-current]');
  const galleryCounter = galleryModal?.querySelector('[data-gallery-counter]');
  let galleryImages = [];
  let currentGalleryIndex = 0;

  const showGalleryImage = index => {
    if (!galleryImages.length || !galleryCurrentImage) return;
    currentGalleryIndex = (index + galleryImages.length) % galleryImages.length;
    galleryCurrentImage.src = galleryImages[currentGalleryIndex];
    if (galleryCounter) galleryCounter.textContent = `${currentGalleryIndex + 1} / ${galleryImages.length}`;
  };

  const openExperienceGallery = button => {
    const gallery = button.closest('[data-experience-gallery]');
    galleryImages = [...(gallery?.querySelectorAll('[data-gallery-image]') || [])]
      .map(image => image.src);
    if (!galleryModal || !galleryImages.length) return;
    showGalleryImage(Number(button.dataset.galleryIndex) || 0);
    galleryModal.hidden = false;
    galleryModal.querySelector('[data-gallery-close]')?.focus();
  };

  const closeExperienceGallery = () => {
    if (galleryModal) galleryModal.hidden = true;
    if (galleryCurrentImage) galleryCurrentImage.removeAttribute('src');
    galleryImages = [];
  };

  galleryModal?.addEventListener('click', event => {
    if (event.target === galleryModal || event.target.closest('[data-gallery-close]')) {
      closeExperienceGallery();
      return;
    }
    if (event.target.closest('[data-gallery-previous]')) {
      showGalleryImage(currentGalleryIndex - 1);
    } else if (event.target.closest('[data-gallery-next]')) {
      showGalleryImage(currentGalleryIndex + 1);
    }
  });
  document.addEventListener('keydown', event => {
    if (!galleryModal || galleryModal.hidden) return;
    if (event.key === 'Escape') closeExperienceGallery();
    if (event.key === 'ArrowLeft') showGalleryImage(currentGalleryIndex - 1);
    if (event.key === 'ArrowRight') showGalleryImage(currentGalleryIndex + 1);
  });

  const createExperienceGallery = images => {
    const gallery = document.createElement('div');
    gallery.className = 'experience-gallery';
    gallery.dataset.experienceGallery = '';
    const grid = document.createElement('div');
    grid.className = 'experience-gallery-grid';
    grid.dataset.visibleCount = String(Math.min(images.length, 5));

    images.forEach((photo, index) => {
      const tile = document.createElement('button');
      tile.className = 'experience-gallery-photo';
      tile.type = 'button';
      tile.dataset.galleryIndex = String(index);
      if (index >= 5) tile.classList.add('experience-gallery-photo-hidden');

      const image = document.createElement('img');
      image.src = photo.imageUrl;
      image.alt = `Foto ${index + 1} de la experiencia`;
      image.dataset.galleryImage = '';
      tile.append(image);

      if (index === 4 && images.length > 5) {
        const more = document.createElement('span');
        more.className = 'experience-gallery-more';
        more.textContent = `Ver más (+${images.length - 5})`;
        tile.append(more);
      }
      grid.append(tile);
    });

    gallery.append(grid);
    return gallery;
  };

  const search = document.getElementById('eventSearch');
  const category = document.getElementById('categoryFilter');
  const filterEvents = () => {
    const cards = [...document.querySelectorAll('#eventList .event-card')];
    let visible = 0;
    cards.forEach(card => {
      const matchesSearch = (card.dataset.title || '').toLowerCase().includes((search?.value || '').toLowerCase());
      const matchesCategory = !category || category.value === 'Todas las categorías' || card.dataset.category === category.value;
      card.hidden = !(matchesSearch && matchesCategory);
      if (!card.hidden) visible++;
    });
    const count = document.getElementById('resultCount');
    if (count) count.firstChild.textContent = visible + ' eventos';
  };
  search?.addEventListener('input', filterEvents);
  category?.addEventListener('change', filterEvents);

  const createPostElement = (post, removable = true) => {
    const article = document.createElement('article');
    article.className = 'post-card';
    article.dataset.experienceId = post.id;
    const author = document.createElement('div');
    author.className = 'post-author';
    author.innerHTML = '<span class="avatar avatar-md" aria-hidden="true"></span><div><strong></strong><span></span></div>';
    author.querySelector('strong').textContent = post.author;
    author.querySelector('span:last-child').textContent = post.createdAt || 'Ahora';
    if (removable) {
      const button = document.createElement('button');
      button.className = 'post-delete';
      button.type = 'button';
      button.dataset.deleteExperience = post.id;
      button.textContent = 'Eliminar';
      author.append(button);
    }
    article.append(author);
    const content = document.createElement('p');
    content.textContent = post.content;
    article.append(content);
    const images = Array.isArray(post.images)
      ? post.images.filter(image => image?.imageUrl)
      : (post.imageUrl ? [{ imageUrl: post.imageUrl }] : []);
    const videos = images.filter(image => image.mediaType?.startsWith('video/'));
    videos.forEach(videoData => {
      const media = document.createElement('div');
      media.className = 'post-media';
      const video = document.createElement('video');
      video.src = videoData.imageUrl;
      video.controls = true;
      media.append(video);
      article.append(media);
    });
    const photos = images.filter(image => !image.mediaType?.startsWith('video/'));
    if (photos.length) article.append(createExperienceGallery(photos));
    return article;
  };

  const removeExperienceFromPage = id => {
    document.querySelectorAll(`[data-experience-id="${id}"]`).forEach(element => element.remove());
  };

  document.addEventListener('click', async event => {
    const galleryButton = event.target.closest('[data-gallery-index]');
    if (galleryButton) {
      openExperienceGallery(galleryButton);
      return;
    }

    const deleteComment = event.target.closest('[data-delete-comment]');
    if (deleteComment) {
      const commentId = deleteComment.dataset.deleteComment;
      const eventId = document.getElementById('commentForm')?.dataset.eventId;
      if (!eventId || !confirm('¿Quieres eliminar este comentario? Esta acción no se puede deshacer.')) return;
      deleteComment.disabled = true;
      try {
        await jsonRequest(`/api/events/${eventId}/comments/${commentId}`, { method: 'DELETE' });
        deleteComment.closest('[data-comment-id]')?.remove();
      } catch (error) {
        alert(error.message);
        deleteComment.disabled = false;
      }
      return;
    }

    const deleteButton = event.target.closest('[data-delete-experience]');
    if (deleteButton) {
      const id = deleteButton.dataset.deleteExperience;
      if (!confirm('¿Quieres eliminar esta publicación? Esta acción no se puede deshacer.')) return;
      deleteButton.disabled = true;
      try {
        await jsonRequest(`/api/experiences/${id}`, { method: 'DELETE' });
        removeExperienceFromPage(id);
      } catch (error) {
        alert(error.message);
        deleteButton.disabled = false;
      }
      return;
    }

    const removeEvent = event.target.closest('.remove-event');
    if (removeEvent) {
      if (!confirm('¿Quieres quitar este evento de tus eventos guardados?')) return;
      try {
        await jsonRequest(`/api/events/${removeEvent.dataset.eventId}/registration`, { method: 'DELETE' });
        removeEvent.closest('.registered-event')?.remove();
      } catch (error) {
        alert(error.message);
      }
    }
  });

  const publishModal = document.getElementById('publishModal');
  const publishText = document.getElementById('publishText');
  const publishMedia = document.getElementById('publishMedia');
  const publishButton = document.getElementById('publishButton');
  const publishMediaPreview = document.getElementById('publishMediaPreview');
  let mediaUrls = [];

  const clearMediaPreview = () => {
    mediaUrls.forEach(url => URL.revokeObjectURL(url));
    mediaUrls = [];
    publishMediaPreview?.replaceChildren();
    if (publishMediaPreview) publishMediaPreview.hidden = true;
  };
  const clearMediaSelection = () => {
    if (publishMedia) publishMedia.value = '';
    clearMediaPreview();
  };

  const closePublishModal = () => {
    if (publishModal) publishModal.hidden = true;
  };
  document.getElementById('openPublish')?.addEventListener('click', () => {
    if (publishModal) publishModal.hidden = false;
  });
  document.getElementById('closePublish')?.addEventListener('click', closePublishModal);
  document.getElementById('cancelPublish')?.addEventListener('click', () => {
    if (publishText) publishText.value = '';
    clearMediaSelection();
    if (publishButton) publishButton.disabled = true;
    closePublishModal();
  });
  publishModal?.addEventListener('click', event => {
    if (event.target === publishModal) closePublishModal();
  });
  publishText?.addEventListener('input', () => {
    if (publishButton) publishButton.disabled = !publishText.value.trim();
  });
  publishMedia?.addEventListener('change', () => {
    const files = [...(publishMedia.files || [])];
    clearMediaPreview();
    if (!files.length || !publishMediaPreview) return;
    if (files.length > 10) {
      alert('Cada publicación puede incluir hasta 10 fotos.');
      clearMediaSelection();
      return;
    }
    const supportedTypes = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];
    const hasUnsupportedType = files.some(file => !supportedTypes.includes(file.type.toLowerCase()));
    const hasOversizedFile = files.some(file => file.size > 5 * 1024 * 1024);
    if (hasUnsupportedType || hasOversizedFile) {
      alert(hasUnsupportedType
        ? 'Formato no soportado. Usa JPG, JPEG, PNG o WEBP.'
        : 'Cada imagen no puede superar los 5 MB.');
      clearMediaSelection();
      return;
    }
    files.forEach((file, index) => {
      const url = URL.createObjectURL(file);
      mediaUrls.push(url);
      const preview = document.createElement('img');
      preview.src = url;
      preview.alt = `Vista previa ${index + 1}`;
      publishMediaPreview.append(preview);
    });
    publishMediaPreview.hidden = false;
  });
  publishButton?.addEventListener('click', async () => {
    if (!publishText?.value.trim()) return;
    const form = new FormData();
    form.append('content', publishText.value.trim());
    [...(publishMedia?.files || [])].forEach(file => form.append('media', file));
    publishButton.disabled = true;
    try {
      const post = await jsonRequest('/api/experiences', { method: 'POST', body: form });
      document.getElementById('newPosts')?.prepend(createPostElement(post));
      publishText.value = '';
      clearMediaSelection();
      closePublishModal();
    } catch (error) {
      alert(error.message);
    } finally {
      publishButton.disabled = false;
    }
  });

  const loadMoreContainer = document.getElementById('loadMoreContainer');
  const loadMorePosts = document.getElementById('loadMorePosts');
  let nextExperiencePage = 1;
  let loadingMoreExperiences = false;
  let hasMoreExperiences = true;

  const loadNextExperiences = async () => {
    if (loadingMoreExperiences || !hasMoreExperiences || !loadMorePosts) return;
    loadingMoreExperiences = true;
    loadMorePosts.disabled = true;
    loadMorePosts.textContent = 'Cargando...';
    try {
      const page = await jsonRequest(`/api/experiences?page=${nextExperiencePage}&size=10`);
      const loadMoreTarget = loadMoreContainer;
      page.content.forEach(post => {
        const element = createPostElement(post, post.canDelete === true);
        loadMoreTarget?.parentElement?.insertBefore(element, loadMoreTarget);
      });
      nextExperiencePage = page.currentPage + 1;
      hasMoreExperiences = page.hasNext;
      if (!hasMoreExperiences) {
        loadMoreContainer?.remove();
      } else {
        loadMorePosts.disabled = false;
        loadMorePosts.textContent = 'Cargar más experiencias';
      }
      filterExperiences();
    } catch (error) {
      loadMorePosts.disabled = false;
      loadMorePosts.textContent = 'Cargar más experiencias';
      alert(error.message);
    } finally {
      loadingMoreExperiences = false;
    }
  };

  loadMorePosts?.addEventListener('click', loadNextExperiences);

  const commentInput = document.getElementById('commentInput');
  const commentButton = document.getElementById('commentButton');
  commentInput?.addEventListener('input', () => {
    if (commentButton) commentButton.disabled = !commentInput.value.trim();
  });
  document.getElementById('commentForm')?.addEventListener('submit', async event => {
    event.preventDefault();
    if (!commentInput?.value.trim()) return;
    const form = new URLSearchParams({ content: commentInput.value.trim() });
    const eventId = event.currentTarget.dataset.eventId;
    commentButton.disabled = true;
    try {
      const comment = await jsonRequest(`/api/events/${eventId}/comments`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: form
      });
      const article = document.createElement('article');
      article.className = 'comment-item';
      article.dataset.commentId = comment.id;
      article.innerHTML = '<span class="avatar avatar-md" aria-hidden="true"></span><div><strong></strong><p></p><span></span></div>';
      article.querySelector('strong').textContent = comment.author;
      article.querySelector('p').textContent = comment.content;
      article.querySelector('span:last-child').textContent = comment.createdAt;
      const deleteButton = document.createElement('button');
      deleteButton.className = 'comment-delete';
      deleteButton.type = 'button';
      deleteButton.dataset.deleteComment = comment.id;
      deleteButton.textContent = 'Eliminar';
      article.append(deleteButton);
      document.getElementById('commentList')?.prepend(article);
      commentInput.value = '';
    } catch (error) {
      alert(error.message);
    } finally {
      commentButton.disabled = !commentInput.value.trim();
    }
  });

  document.querySelectorAll('[data-save-event]').forEach(button => button.addEventListener('click', async () => {
    const id = button.dataset.eventId;
    const saved = button.dataset.saved === 'true';
    try {
      if (saved) {
        await jsonRequest(`/api/events/${id}/registration`, { method: 'DELETE' });
      } else {
        await jsonRequest(`/api/events/${id}/registration`, { method: 'POST' });
      }
      document.querySelectorAll(`[data-save-event][data-event-id="${id}"]`).forEach(otherButton => {
        otherButton.dataset.saved = String(!saved);
        const label = otherButton.querySelector('span');
        if (label) label.textContent = saved ? 'Guardar en mis eventos →' : 'Quitar de mis eventos';
        else otherButton.textContent = saved ? 'Guardar evento' : 'Quitar evento';
      });
    } catch (error) {
      alert(error.message);
    }
  }));

  const experienceSearch = document.getElementById('experienceSearch');
  const filterExperiences = () => {
    const cards = [...document.querySelectorAll('.feed article.post-card')];
    const query = experienceSearch?.value.trim().toLowerCase() || '';
    let visible = 0;
    cards.forEach(card => {
      card.hidden = query.length > 0 && !card.textContent.toLowerCase().includes(query);
      if (!card.hidden) visible++;
    });
    const count = document.getElementById('experienceSearchCount');
    if (count) count.textContent = query ? `${visible} resultado${visible === 1 ? '' : 's'}` : '';
  };
  experienceSearch?.addEventListener('input', filterExperiences);

  const profileEditModal = document.getElementById('profileEditModal');
  const profileEditForm = document.getElementById('profileEditForm');
  const originalProfile = profileEditForm ? Object.fromEntries(new FormData(profileEditForm).entries()) : null;
  const closeProfileEditModal = () => {
    if (profileEditForm && originalProfile) {
      Object.entries(originalProfile).forEach(([name, value]) => {
        const field = profileEditForm.elements.namedItem(name);
        if (field) field.value = value;
      });
    }
    const error = document.getElementById('profileEditError');
    if (error) { error.hidden = true; error.textContent = ''; }
    if (profileEditModal) profileEditModal.hidden = true;
  };
  document.getElementById('openProfileEdit')?.addEventListener('click', () => {
    if (profileEditModal) profileEditModal.hidden = false;
  });
  document.getElementById('closeProfileEdit')?.addEventListener('click', closeProfileEditModal);
  document.getElementById('cancelProfileEdit')?.addEventListener('click', closeProfileEditModal);
  profileEditModal?.addEventListener('click', event => {
    if (event.target === profileEditModal) closeProfileEditModal();
  });
  profileEditForm?.addEventListener('submit', async event => {
    event.preventDefault();
    if (!profileEditForm.reportValidity()) return;
    const submitButton = profileEditForm.querySelector('button[type="submit"]');
    const error = document.getElementById('profileEditError');
    submitButton.disabled = true;
    try {
      const headers = new Headers({ 'X-Requested-With': 'XMLHttpRequest' });
      const token = csrfToken();
      if (token) headers.set('X-XSRF-TOKEN', token);
      const response = await fetch(profileEditForm.action, {
        method: 'POST',
        body: new URLSearchParams(new FormData(profileEditForm)),
        headers
      });
      if (response.redirected && response.url) return location.assign(response.url);
      throw new Error('El servidor no confirmó el cambio.');
    } catch (saveError) {
      if (error) { error.textContent = saveError.message; error.hidden = false; }
    } finally {
      submitButton.disabled = false;
    }
  });

  document.querySelectorAll('.admin-tab').forEach(button => button.addEventListener('click', () => {
    document.querySelectorAll('.admin-panel').forEach(panel => panel.hidden = panel.id !== button.dataset.panel);
    document.querySelectorAll('.admin-menu .admin-tab').forEach(tab => tab.classList.toggle('active', tab.dataset.panel === button.dataset.panel));
  }));
  const params = new URLSearchParams(location.search);
  if (params.get('tab') === 'list') document.querySelector('[data-panel="list"]')?.click();
});
