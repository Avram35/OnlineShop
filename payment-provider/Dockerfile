# Simulirani provajder placanja.
FROM eclipse-temurin:25-jdk
WORKDIR /app
COPY PaymentProvider.java .
# kompajlira se jednom pri pravljenju slike
RUN javac PaymentProvider.java
# ne radi kao root
USER 1000
EXPOSE 8090
CMD ["java", "PaymentProvider"]
