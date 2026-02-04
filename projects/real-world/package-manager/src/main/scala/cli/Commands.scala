package cli

import cats.effect._
import cats.implicits._
import com.monovore.decline._
import com.monovore.decline.effect._
import models._
import resolvers._
import services._
import java.nio.file.Paths

object Commands {
  
  val installCmd = Opts.subcommand("install", "Install all dependencies from manifest") {
    Opts.unit
  }.map(_ => Install)
  
  val addCmd = Opts.subcommand("add", "Add a package to dependencies") {
    (
      Opts.argument[String]("package"),
      Opts.option[String]("version", "Package version constraint", "v").orNone
    ).mapN(Add)
  }
  
  val removeCmd = Opts.subcommand("remove", "Remove a package from dependencies") {
    Opts.argument[String]("package").map(Remove)
  }
  
  val showCmd = Opts.subcommand("show", "Show package information") {
    Opts.argument[String]("package").map(Show)
  }
  
  val treeCmd = Opts.subcommand("tree", "Show dependency tree") {
    Opts.unit
  }.map(_ => Tree)
  
  val listCmd = Opts.subcommand("list", "List installed packages") {
    Opts.unit
  }.map(_ => List)
  
  val initCmd = Opts.subcommand("init", "Initialize a new package") {
    Opts.unit
  }.map(_ => Init)
  
  val allCommands = installCmd orElse addCmd orElse removeCmd orElse showCmd orElse treeCmd orElse listCmd orElse initCmd
}

sealed trait Command
case object Install extends Command
case class Add(packageName: String, version: Option[String]) extends Command
case class Remove(packageName: String) extends Command
case class Show(packageName: String) extends Command
case object Tree extends Command
case object List extends Command
case object Init extends Command

class CommandHandler(
  manifestService: ManifestService,
  lockService: LockService,
  resolver: DependencyResolver,
  registry: PackageRegistry
) {
  
  def handle(cmd: Command): IO[Unit] = cmd match {
    case Install => handleInstall()
    case Add(pkg, ver) => handleAdd(pkg, ver)
    case Remove(pkg) => handleRemove(pkg)
    case Show(pkg) => handleShow(pkg)
    case Tree => handleTree()
    case List => handleList()
    case Init => handleInit()
  }
  
  private def handleInstall(): IO[Unit] = {
    for {
      _ <- IO.println("📦 Installing dependencies...")
      manifestOpt <- manifestService.loadManifest()
      manifest <- manifestOpt match {
        case Some(m) => IO.pure(m)
        case None => IO.raiseError(new Exception("No package.yaml found. Run 'pkgman init' first."))
      }
      _ <- IO.println(s"Installing dependencies for ${manifest.name}...")
      
      // Parse dependencies
      deps <- manifest.dependencies.toList.traverse { case (name, constraint) =>
        VersionConstraint.parse(constraint) match {
          case Right(vc) => IO.pure((name, vc))
          case Left(err) => IO.raiseError(new Exception(s"Invalid version constraint for $name: $err"))
        }
      }
      
      // Create root package
      rootVersion <- Version.parse(manifest.version) match {
        case Right(v) => IO.pure(v)
        case Left(err) => IO.raiseError(new Exception(s"Invalid version: $err"))
      }
      
      rootPkg = Package(manifest.name, rootVersion, deps.toMap)
      
      // Resolve dependencies
      resolveResult <- resolver.resolve(rootPkg, registry)
      resolved <- resolveResult match {
        case Right(r) => IO.pure(r)
        case Left(err) => IO.raiseError(new Exception(s"Resolution failed: $err"))
      }
      
      // Save lock file
      lockFile = LockFile(resolved)
      _ <- lockService.saveLockFile(lockFile)
      
      _ <- IO.println(s"✓ Installed ${resolved.size} packages")
      _ <- resolved.values.toList.traverse { pkg =>
        IO.println(s"  - ${pkg.name}@${pkg.version}")
      }
    } yield ()
  }
  
  private def handleAdd(packageName: String, versionOpt: Option[String]): IO[Unit] = {
    for {
      _ <- IO.println(s"Adding $packageName...")
      constraint <- versionOpt match {
        case Some(v) => VersionConstraint.parse(v) match {
          case Right(vc) => IO.pure(vc)
          case Left(err) => IO.raiseError(new Exception(err))
        }
        case None => IO.pure(VersionConstraint("^", Version(1, 0, 0)))
      }
      
      // Check if package exists
      pkgOpt <- registry.findPackage(packageName, constraint)
      pkg <- pkgOpt match {
        case Some(p) => IO.pure(p)
        case None => IO.raiseError(new Exception(s"Package $packageName not found"))
      }
      
      // Update manifest
      manifestOpt <- manifestService.loadManifest()
      manifest <- manifestOpt match {
        case Some(m) => IO.pure(m)
        case None => IO.raiseError(new Exception("No package.yaml found"))
      }
      
      updated = manifest.copy(
        dependencies = manifest.dependencies + (packageName -> constraint.toString)
      )
      
      _ <- manifestService.saveManifest(updated)
      _ <- IO.println(s"✓ Added $packageName@${pkg.version}")
      _ <- IO.println("Run 'pkgman install' to install the package")
    } yield ()
  }
  
  private def handleRemove(packageName: String): IO[Unit] = {
    for {
      _ <- IO.println(s"Removing $packageName...")
      manifestOpt <- manifestService.loadManifest()
      manifest <- manifestOpt match {
        case Some(m) => IO.pure(m)
        case None => IO.raiseError(new Exception("No package.yaml found"))
      }
      
      updated = manifest.copy(
        dependencies = manifest.dependencies - packageName
      )
      
      _ <- manifestService.saveManifest(updated)
      _ <- IO.println(s"✓ Removed $packageName")
      _ <- IO.println("Run 'pkgman install' to update lock file")
    } yield ()
  }
  
  private def handleShow(packageName: String): IO[Unit] = {
    for {
      versions <- registry.getPackageVersions(packageName)
      _ <- if (versions.isEmpty) {
        IO.println(s"Package $packageName not found")
      } else {
        for {
          _ <- IO.println(s"📦 $packageName")
          _ <- IO.println(s"Available versions:")
          _ <- versions.traverse(v => IO.println(s"  - $v"))
        } yield ()
      }
    } yield ()
  }
  
  private def handleTree(): IO[Unit] = {
    for {
      lockOpt <- lockService.loadLockFile()
      lock <- lockOpt match {
        case Some(l) => IO.pure(l)
        case None => IO.raiseError(new Exception("No lock file found. Run 'pkgman install' first."))
      }
      
      manifestOpt <- manifestService.loadManifest()
      manifest <- manifestOpt match {
        case Some(m) => IO.pure(m)
        case None => IO.raiseError(new Exception("No package.yaml found"))
      }
      
      rootVersion <- Version.parse(manifest.version) match {
        case Right(v) => IO.pure(v)
        case Left(err) => IO.raiseError(new Exception(err))
      }
      
      deps = manifest.dependencies.map { case (name, constraint) =>
        name -> VersionConstraint("=", lock.packages(name).version)
      }
      
      rootPkg = Package(manifest.name, rootVersion, deps)
      tree = resolver.buildDependencyTree(rootPkg, lock.packages)
      
      _ <- IO.println(tree.pretty())
    } yield ()
  }
  
  private def handleList(): IO[Unit] = {
    for {
      lockOpt <- lockService.loadLockFile()
      lock <- lockOpt match {
        case Some(l) => IO.pure(l)
        case None => IO.raiseError(new Exception("No lock file found. Run 'pkgman install' first."))
      }
      
      _ <- IO.println("Installed packages:")
      _ <- lock.packages.values.toList.sortBy(_.name).traverse { pkg =>
        IO.println(s"  ${pkg.name}@${pkg.version}")
      }
    } yield ()
  }
  
  private def handleInit(): IO[Unit] = {
    for {
      _ <- IO.println("Initializing new package...")
      _ <- IO.print("Package name: ")
      name <- IO.readLine
      _ <- IO.print("Version (1.0.0): ")
      version <- IO.readLine.map(v => if (v.isEmpty) "1.0.0" else v)
      _ <- IO.print("Description: ")
      description <- IO.readLine
      _ <- IO.print("Author: ")
      author <- IO.readLine
      
      manifest = PackageManifest(
        name = name,
        version = version,
        description = if (description.isEmpty) None else Some(description),
        author = if (author.isEmpty) None else Some(author),
        license = Some("MIT")
      )
      
      _ <- manifestService.saveManifest(manifest)
      _ <- IO.println(s"✓ Created package.yaml")
    } yield ()
  }
}
