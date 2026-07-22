# --- 1. fáza: build ---------------------------------------------------------
# Zdrojáky, Maven ani stiahnuté závislosti sa nemajú dostať do bežiaceho image.
# Preto sa builduje v samostatnej fáze a do runtime image ide výhradne hotový jar.
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /build

# Najprv len wrapper a pom — táto vrstva sa prebuilduje až pri zmene závislostí.
# Keby sa `COPY src` robilo skôr, každá úprava jedného .java súboru by znamenala
# znovu stiahnuť celý Maven repozitár.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Repozitár sa vyvíja na Windows, kde súborový systém nenesie príznak spustiteľnosti.
# Bez tohto by `./mvnw` v Linux kontajneri skončil na "permission denied".
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
# -DskipTests je zámerné: integračné testy bežia na Testcontainers, ktoré v build
# kontexte nemajú prístup k Docker daemonovi. Testy sú vecou `./mvnw verify`
# na hostiteľovi a v CI, nie image buildu.
RUN ./mvnw -B package -DskipTests

# --- 2. fáza: runtime -------------------------------------------------------
# JRE, nie JDK — kompilátor a nástroje v produkčnom image nemajú čo robiť.
FROM eclipse-temurin:25-jre
WORKDIR /app

# Beh pod non-root používateľom: prípadné prelomenie aplikácie nedáva root
# v kontajneri. Jar zámerne zostáva vlastnený rootom a pre `app` je len na
# čítanie — aplikácia nemá dôvod prepisovať vlastný artefakt.
RUN groupadd --system app && useradd --system --gid app app
COPY --from=builder /build/target/*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
