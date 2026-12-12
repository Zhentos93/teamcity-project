# Версия официальной основы совпадает с тестируемым сервером.
ARG TEAMCITY_VERSION=2026.2.2
# Официальный агент уже содержит JDK 21, Git и curl.
FROM jetbrains/teamcity-agent:${TEAMCITY_VERSION}-linux-sudo
# Установка инструментов выполняется при сборке образа.
USER root
# Версия Maven фиксирована для воспроизводимости проверочных сборок.
ARG MAVEN_VERSION=3.9.9
# Скачиваем Maven из Central и проверяем опубликованную SHA-512 перед распаковкой.
RUN set -eu; base="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MAVEN_VERSION}/apache-maven-${MAVEN_VERSION}-bin.tar.gz"; curl -fsSL --retry 3 "$base" -o /tmp/maven.tar.gz; curl -fsSL --retry 3 "$base.sha512" -o /tmp/maven.sha512; printf '%s  /tmp/maven.tar.gz\n' "$(cat /tmp/maven.sha512)" | sha512sum -c -; mkdir -p /opt/maven; tar -xzf /tmp/maven.tar.gz -C /opt/maven --strip-components=1; rm /tmp/maven.tar.gz /tmp/maven.sha512
# Maven обнаруживается TeamCity через MAVEN_HOME и PATH.
ENV MAVEN_HOME=/opt/maven
# Расположение Java наследуется из официального образа.
ENV PATH="/opt/maven/bin:${PATH}"
# Проверка инструментов делает ошибку образа видимой до регистрации агента.
RUN java -version && git --version && mvn --version
# Возвращаем непривилегированного пользователя официального образа.
USER buildagent
