# Прежний профиль оставлен до реальной приёмки новых браузеров; env.sh его больше не собирает.
# Сохраняем согласованные версии Chrome и ChromeDriver из референса проекта.
FROM selenoid/vnc:chrome_128.0
# Штатный launcher Chrome принадлежит root, после правки возвращаем исходного пользователя.
USER root
# В Chrome 128 неполная CSS Anchor Positioning ломает меню TeamCity; выключаем её, чтобы интерфейс использовал штатное резервное позиционирование.
RUN grep -Fq -- '--no-sandbox --disable-gpu "$@"' /opt/google/chrome/google-chrome && sed -i 's/--no-sandbox --disable-gpu/--no-sandbox --disable-gpu --disable-blink-features=CSSAnchorPositioning/' /opt/google/chrome/google-chrome
# Сохраняем стандартные entrypoint, VNC, WebDriver и непривилегированного пользователя базового образа.
USER selenium
