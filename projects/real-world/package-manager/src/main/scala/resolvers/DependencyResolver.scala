package resolvers

import cats.effect._
import cats.implicits._
import models._
import scala.collection.mutable

class DependencyResolver {
  
  def resolve(
    rootPackage: Package,
    registry: PackageRegistry
  ): IO[Either[String, Map[String, ResolvedPackage]]] = {
    val resolved = mutable.Map[String, ResolvedPackage]()
    val visiting = mutable.Set[String]()
    
    def resolvePackage(pkg: Package, constraint: Option[VersionConstraint]): IO[Either[String, Unit]] = {
      // Check if we're already resolving this package (circular dependency)
      if (visiting.contains(pkg.name)) {
        return IO.pure(Left(s"Circular dependency detected: ${pkg.name}"))
      }
      
      // Check if already resolved
      resolved.get(pkg.name) match {
        case Some(existing) =>
          // Verify version compatibility
          constraint match {
            case Some(c) if !c.satisfies(existing.version) =>
              IO.pure(Left(s"Version conflict for ${pkg.name}: need ${c}, but ${existing.version} is already resolved"))
            case _ =>
              IO.pure(Right(()))
          }
        
        case None =>
          visiting.add(pkg.name)
          
          val result = for {
            // Resolve all dependencies
            depResults <- pkg.dependencies.toList.traverse { case (depName, depConstraint) =>
              for {
                depPkgOpt <- registry.findPackage(depName, depConstraint)
                result <- depPkgOpt match {
                  case Some(depPkg) => resolvePackage(depPkg, Some(depConstraint))
                  case None => IO.pure(Left(s"Package not found: $depName with constraint $depConstraint"))
                }
              } yield result
            }
          } yield {
            if (depResults.exists(_.isLeft)) {
              Left(depResults.collectFirst { case Left(err) => err }.get)
            } else {
              // Add to resolved
              val deps = pkg.dependencies.map { case (name, _) =>
                name -> resolved(name).version
              }
              resolved(pkg.name) = ResolvedPackage(pkg.name, pkg.version, deps)
              Right(())
            }
          }
          
          result.map { r =>
            visiting.remove(pkg.name)
            r
          }
      }
    }
    
    resolvePackage(rootPackage, None).map(_.map(_ => resolved.toMap))
  }
  
  def buildDependencyTree(
    pkg: Package,
    resolved: Map[String, ResolvedPackage],
    visited: Set[String] = Set.empty
  ): DependencyTree = {
    if (visited.contains(pkg.name)) {
      DependencyTree(pkg.name, pkg.version, Nil)
    } else {
      val newVisited = visited + pkg.name
      val depTrees = pkg.dependencies.keys.toList.flatMap { depName =>
        resolved.get(depName).map { resolvedDep =>
          val depPkg = Package(
            resolvedDep.name,
            resolvedDep.version,
            resolvedDep.dependencies.map { case (n, v) => n -> VersionConstraint("=", v) }
          )
          buildDependencyTree(depPkg, resolved, newVisited)
        }
      }
      DependencyTree(pkg.name, pkg.version, depTrees)
    }
  }
}

trait PackageRegistry {
  def findPackage(name: String, constraint: VersionConstraint): IO[Option[Package]]
  def getPackageVersions(name: String): IO[List[Version]]
}

class InMemoryRegistry extends PackageRegistry {
  private val packages = mutable.Map[String, List[Package]]()
  
  def addPackage(pkg: Package): Unit = {
    val existing = packages.getOrElse(pkg.name, Nil)
    packages(pkg.name) = (pkg :: existing).sortBy(_.version)(Version.ordering.reverse)
  }
  
  def findPackage(name: String, constraint: VersionConstraint): IO[Option[Package]] = IO {
    packages.get(name).flatMap { versions =>
      versions.find(pkg => constraint.satisfies(pkg.version))
    }
  }
  
  def getPackageVersions(name: String): IO[List[Version]] = IO {
    packages.get(name).map(_.map(_.version)).getOrElse(Nil)
  }
}

object SampleRegistry {
  def createSampleRegistry(): InMemoryRegistry = {
    val registry = new InMemoryRegistry()
    
    // Add sample packages
    registry.addPackage(Package(
      "cats-core",
      Version(2, 10, 0),
      Map("cats-kernel" -> VersionConstraint("=", Version(2, 10, 0))),
      Some("Category theory abstractions for Scala"),
      Some("Typelevel"),
      Some("MIT")
    ))
    
    registry.addPackage(Package(
      "cats-core",
      Version(2, 9, 0),
      Map("cats-kernel" -> VersionConstraint("=", Version(2, 9, 0))),
      Some("Category theory abstractions for Scala"),
      Some("Typelevel"),
      Some("MIT")
    ))
    
    registry.addPackage(Package(
      "cats-kernel",
      Version(2, 10, 0),
      Map.empty,
      Some("Cats kernel - type classes"),
      Some("Typelevel"),
      Some("MIT")
    ))
    
    registry.addPackage(Package(
      "cats-kernel",
      Version(2, 9, 0),
      Map.empty,
      Some("Cats kernel - type classes"),
      Some("Typelevel"),
      Some("MIT")
    ))
    
    registry.addPackage(Package(
      "cats-effect",
      Version(3, 5, 2),
      Map("cats-core" -> VersionConstraint("^", Version(2, 9, 0))),
      Some("Functional effects for Scala"),
      Some("Typelevel"),
      Some("Apache-2.0")
    ))
    
    registry.addPackage(Package(
      "http4s-core",
      Version(0, 23, 23),
      Map(
        "cats-effect" -> VersionConstraint("^", Version(3, 3, 0)),
        "cats-core" -> VersionConstraint("^", Version(2, 8, 0))
      ),
      Some("HTTP library for Scala"),
      Some("http4s"),
      Some("Apache-2.0")
    ))
    
    registry.addPackage(Package(
      "circe-core",
      Version(0, 14, 6),
      Map("cats-core" -> VersionConstraint("^", Version(2, 6, 0))),
      Some("JSON library for Scala"),
      Some("Circe"),
      Some("Apache-2.0")
    ))
    
    registry.addPackage(Package(
      "circe-parser",
      Version(0, 14, 6),
      Map("circe-core" -> VersionConstraint("=", Version(0, 14, 6))),
      Some("JSON parser for Circe"),
      Some("Circe"),
      Some("Apache-2.0")
    ))
    
    registry
  }
}
