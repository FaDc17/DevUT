ALTER TABLE users RENAME COLUMN email TO correo;
ALTER TABLE users RENAME COLUMN first_name TO nombre;
ALTER TABLE users RENAME COLUMN last_name TO apellido;
ALTER TABLE users RENAME COLUMN password TO contrasena;
ALTER TABLE users RENAME COLUMN role TO rol;

ALTER TABLE events RENAME COLUMN title TO titulo;
ALTER TABLE events RENAME COLUMN category TO categoria;
ALTER TABLE events RENAME COLUMN date TO fecha;
ALTER TABLE events RENAME COLUMN time TO hora;
ALTER TABLE events RENAME COLUMN place TO lugar;
ALTER TABLE events RENAME COLUMN description TO descripcion;
ALTER TABLE events RENAME COLUMN accent TO acento;
ALTER TABLE events RENAME COLUMN image_url TO url_imagen;

ALTER TABLE experiences RENAME COLUMN author TO autor;
ALTER TABLE experiences RENAME COLUMN content TO contenido;
ALTER TABLE experiences RENAME COLUMN image_url TO url_imagen;
ALTER TABLE experiences RENAME COLUMN media_type TO tipo_media;
ALTER TABLE experiences RENAME COLUMN storage_key TO clave_almacenamiento;
ALTER TABLE experiences RENAME COLUMN created_at TO creado_en;
ALTER TABLE experiences RENAME COLUMN user_id TO usuario_id;

ALTER TABLE experience_images RENAME COLUMN experience_id TO experiencia_id;
ALTER TABLE experience_images RENAME COLUMN image_url TO url_imagen;
ALTER TABLE experience_images RENAME COLUMN media_type TO tipo_media;
ALTER TABLE experience_images RENAME COLUMN storage_key TO clave_almacenamiento;
ALTER TABLE experience_images RENAME COLUMN display_order TO orden;

ALTER TABLE event_comments RENAME COLUMN author TO autor;
ALTER TABLE event_comments RENAME COLUMN content TO contenido;
ALTER TABLE event_comments RENAME COLUMN event_id TO evento_id;
ALTER TABLE event_comments RENAME COLUMN created_at TO creado_en;
ALTER TABLE event_comments RENAME COLUMN user_id TO usuario_id;

ALTER TABLE user_events RENAME COLUMN user_id TO usuario_id;
ALTER TABLE user_events RENAME COLUMN event_id TO evento_id;
ALTER TABLE user_events RENAME COLUMN saved_at TO guardado_en;

ALTER TABLE pending_registrations RENAME COLUMN email TO correo;
ALTER TABLE pending_registrations RENAME COLUMN challenge TO desafio;
ALTER TABLE pending_registrations RENAME COLUMN first_name TO nombre;
ALTER TABLE pending_registrations RENAME COLUMN last_name TO apellido;
ALTER TABLE pending_registrations RENAME COLUMN password_hash TO hash_contrasena;
ALTER TABLE pending_registrations RENAME COLUMN code_hash TO hash_codigo;
ALTER TABLE pending_registrations RENAME COLUMN expires_at TO expira_en;
ALTER TABLE pending_registrations RENAME COLUMN sent_at TO enviado_en;
ALTER TABLE pending_registrations RENAME COLUMN window_start TO inicio_ventana;
ALTER TABLE pending_registrations RENAME COLUMN sends TO envios;
ALTER TABLE pending_registrations RENAME COLUMN attempts TO intentos;
