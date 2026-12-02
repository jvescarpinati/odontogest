package br.ufu.pds.dentista;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Garante que os pacotes de domínio não dependam uns dos outros em ciclo. */
class DependenciasEntrePacotesTest {

    private static final Path RAIZ = Path.of("src/main/java/br/ufu/pds/dentista");
    private static final Pattern REFERENCIA =
            Pattern.compile("br\\.ufu\\.pds\\.dentista\\.([a-z]+)\\.");

    @Test
    void pacotesNaoTemDependenciasCirculares() throws IOException {
        Map<String, Set<String>> dependencias = lerDependencias();
        assertThat(dependencias).containsKeys("agendamento", "tratamento", "evolucao");

        Set<String> emCiclo = new TreeSet<>();
        for (String pacote : dependencias.keySet()) {
            if (alcanca(dependencias, pacote)) emCiclo.add(pacote);
        }
        assertThat(emCiclo).as("pacotes em ciclo; dependências: %s", dependencias).isEmpty();
    }

    private static Map<String, Set<String>> lerDependencias() throws IOException {
        Map<String, Set<String>> dependencias = new TreeMap<>();
        try (Stream<Path> arquivos = Files.walk(RAIZ)) {
            for (Path arquivo : arquivos.filter(a -> a.toString().endsWith(".java")).toList()) {
                if (arquivo.getParent().equals(RAIZ)) continue;

                String pacote = RAIZ.relativize(arquivo).getName(0).toString();
                Set<String> destinos = dependencias.computeIfAbsent(pacote, p -> new TreeSet<>());
                Matcher referencia = REFERENCIA.matcher(Files.readString(arquivo));
                while (referencia.find()) {
                    if (!referencia.group(1).equals(pacote)) destinos.add(referencia.group(1));
                }
            }
        }
        return dependencias;
    }

    /** Indica se, seguindo as dependências, é possível voltar ao próprio pacote. */
    private static boolean alcanca(Map<String, Set<String>> dependencias, String origem) {
        Deque<String> fila = new ArrayDeque<>(dependencias.get(origem));
        Set<String> visitados = new HashSet<>();
        while (!fila.isEmpty()) {
            String atual = fila.pop();
            if (atual.equals(origem)) return true;
            if (visitados.add(atual)) fila.addAll(dependencias.getOrDefault(atual, Set.of()));
        }
        return false;
    }
}
