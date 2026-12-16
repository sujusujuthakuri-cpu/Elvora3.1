FROM nginx:1.27-alpine

COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY index.html /usr/share/nginx/html/index.html
COPY app.js /usr/share/nginx/html/app.js
COPY styles.css /usr/share/nginx/html/styles.css
COPY manage.html /usr/share/nginx/html/manage.html
COPY manage.js /usr/share/nginx/html/manage.js
COPY manage.css /usr/share/nginx/html/manage.css
COPY manifest.webmanifest /usr/share/nginx/html/manifest.webmanifest
COPY assets /usr/share/nginx/html/assets

ENV PORT=8080
EXPOSE 8080
