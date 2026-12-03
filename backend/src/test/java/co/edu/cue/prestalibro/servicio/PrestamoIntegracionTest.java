// Parcial individual: el uso de IA está prohibido por las reglas del curso.
package co.edu.cue.prestalibro.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.cue.prestalibro.modelo.Estudiante;
import co.edu.cue.prestalibro.modelo.Libro;
import co.edu.cue.prestalibro.repositorio.EstudianteRepositorio;
import co.edu.cue.prestalibro.repositorio.LibroRepositorio;
import co.edu.cue.prestalibro.repositorio.PrestamoRepositorio;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({PrestamoServicio.class, CalculadoraMulta.class})
class PrestamoIntegracionTest {

    @Autowired
    private PrestamoServicio servicio;

    @Autowired
    private EstudianteRepositorio estudiantes;

    @Autowired
    private LibroRepositorio libros;

    @Autowired
    private PrestamoRepositorio prestamos;

    @Test
    void prestarGuardaElPrestamoConFechaLimiteASieteDiasYDescuentaUnEjemplar() {
        Estudiante ana = crearEstudiante("Ana María Gómez");
        Libro tunel = crearLibro("El túnel", 2);

        DetallePrestamo prestamo = servicio.prestar(ana.getId(), tunel.getId(), LocalDate.of(2026, 12, 1));

        assertThat(prestamo.fechaLimite()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(prestamo.estado()).isEqualTo("ACTIVO");
        assertThat(prestamos.findById(prestamo.id())).isPresent();
        assertThat(libros.findById(tunel.getId()).orElseThrow().getEjemplaresDisponibles()).isEqualTo(1);
    }

    private Estudiante crearEstudiante(String nombre) {
        return estudiantes.save(new Estudiante("cod-" + nombre, nombre));
    }

    private Libro crearLibro(String titulo, int ejemplares) {
        return libros.save(new Libro("isbn-" + titulo, titulo, "Autor de prueba", ejemplares));
    }
    @Test
    void noPermitePrestarMasDeTresLibros() {
        Estudiante estefany = crearEstudiante("Estefany Holguin");
        Libro tunel = crearLibro("El túnel", 3);
        Libro cienAnios = crearLibro("Cien años de soledad", 5);
        Libro cleanCode = crearLibro("Clean Code", 4);
        Libro refactoring = crearLibro("El principito", 2);
        LocalDate fecha = LocalDate.of(2026, 12, 1);

        servicio.prestar(estefany.getId(), tunel.getId(), fecha);
        servicio.prestar(estefany.getId(), cienAnios.getId(), fecha);
        servicio.prestar(estefany.getId(), cleanCode.getId(), fecha);

        OperacionNoPermitidaException excepcion = null;
        try {
            servicio.prestar(estefany.getId(), refactoring.getId(), fecha);
        } catch (OperacionNoPermitidaException e) {
            excepcion = e;
        }

        assertThat(excepcion).isNotNull();
        assertThat(excepcion.getMessage()).isEqualTo("El estudiante ya tiene 3 préstamos activos");
        assertThat(prestamos.countByEstudianteIdAndFechaDevolucionIsNull(estefany.getId())).isEqualTo(3);
    }    @Test
    void calculaMultaYAplicaTopeMaximo() {
        Estudiante estefany = crearEstudiante("Estefany Holguin");
        Libro libro1 = crearLibro("El túnel", 3);
        Libro libro2 = crearLibro("Cien Años de Soledad", 2);
        LocalDate fechaPrestamo = LocalDate.of(2026, 12, 1);

        DetallePrestamo prestamo1 = servicio.prestar(estefany.getId(), libro1.getId(), fechaPrestamo);
        DetallePrestamo prestamo2 = servicio.prestar(estefany.getId(), libro2.getId(), fechaPrestamo);

        DetallePrestamo devuelto1 = servicio.devolver(prestamo1.id(), LocalDate.of(2026, 12, 11));
        DetallePrestamo devuelto2 = servicio.devolver(prestamo2.id(), LocalDate.of(2027, 1, 15));

        assertThat(devuelto1.estado()).isEqualTo("DEVUELTO");
        assertThat(devuelto1.multa()).isEqualTo(3000);
        assertThat(devuelto2.multa()).isEqualTo(20000);
    }

    @Test
    void noPermiteDevolverPrestamoYaDevuelto() {
        Estudiante estefany = crearEstudiante("Estefany Holguin");
        Libro libro1 = crearLibro("El túnel", 3);
        LocalDate fechaPrestamo = LocalDate.of(2026, 12, 1);
        LocalDate fechaDevolucion = LocalDate.of(2026, 12, 5);

        DetallePrestamo prestamo1 = servicio.prestar(estefany.getId(), libro1.getId(), fechaPrestamo);
        servicio.devolver(prestamo1.id(), fechaDevolucion);

        OperacionNoPermitidaException excepcion = null;
        try {
            servicio.devolver(prestamo1.id(), LocalDate.of(2026, 12, 20));
        } catch (OperacionNoPermitidaException e) {
            excepcion = e;
        }

        assertThat(excepcion).isNotNull();
        assertThat(excepcion.getMessage()).isEqualTo("El préstamo ya fue devuelto");
        assertThat(prestamos.findById(prestamo1.id()).orElseThrow().getFechaDevolucion())
                .isEqualTo(fechaDevolucion);
    }
    @Test
    void noPermiteDevolverPrestamoConFechaAnteriorAlPrestamo() {
        Estudiante estefany = crearEstudiante("Estefany Holguin");
        Libro libro1 = crearLibro("La Vorágine", 1);
        LocalDate fechaPrestamo = LocalDate.of(2026, 12, 1);

        DetallePrestamo prestamo1 = servicio.prestar(estefany.getId(), libro1.getId(), fechaPrestamo);

        DatoInvalidoException excepcion = null;
        try {
            servicio.devolver(prestamo1.id(), LocalDate.of(2026, 11, 30));
        } catch (DatoInvalidoException e) {
            excepcion = e;
        }

        assertThat(excepcion).isNotNull();
        assertThat(excepcion.getMessage()).isEqualTo("La fecha de devolución no puede ser anterior a la fecha del préstamo");
        assertThat(prestamos.findById(prestamo1.id()).orElseThrow().getFechaDevolucion())
                .isNull();
    }
}
