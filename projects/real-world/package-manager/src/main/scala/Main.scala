import cats.effect._
import com.monovore.decline.effect._
import cli._
import resolvers._
import services._

object Main extends CommandIOApp(
  name = "pkgman",
  header = "Package Manager - A functional dependency management tool",
  version = "1.0.0"
) {
  
  override def main: Opts[IO[ExitCode]] = Commands.allCommands.map { command =>
    for {
      registry <- IO.pure(SampleRegistry.createSampleRegistry())
      resolver = new DependencyResolver()
      manifestService = new ManifestService()
      lockService = new LockService()
      handler = new CommandHandler(manifestService, lockService, resolver, registry)
      
      _ <- handler.handle(command).handleErrorWith { err =>
        IO.println(s"❌ Error: ${err.getMessage}")
      }
    } yield ExitCode.Success
  }
}
