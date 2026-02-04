package models

case class Version(major: Int, minor: Int, patch: Int, prerelease: Option[String] = None) {
  override def toString: String = {
    val base = s"$major.$minor.$patch"
    prerelease.map(pr => s"$base-$pr").getOrElse(base)
  }
}

object Version {
  def parse(s: String): Either[String, Version] = {
    val parts = s.split("-", 2)
    val version = parts(0)
    val prerelease = if (parts.length > 1) Some(parts(1)) else None
    
    version.split("\\.").toList match {
      case major :: minor :: patch :: Nil =>
        try {
          Right(Version(major.toInt, minor.toInt, patch.toInt, prerelease))
        } catch {
          case _: NumberFormatException => Left(s"Invalid version format: $s")
        }
      case _ => Left(s"Invalid version format: $s (expected major.minor.patch)")
    }
  }
  
  implicit val ordering: Ordering[Version] = new Ordering[Version] {
    def compare(x: Version, y: Version): Int = {
      val majorCmp = x.major.compare(y.major)
      if (majorCmp != 0) return majorCmp
      
      val minorCmp = x.minor.compare(y.minor)
      if (minorCmp != 0) return minorCmp
      
      val patchCmp = x.patch.compare(y.patch)
      if (patchCmp != 0) return patchCmp
      
      (x.prerelease, y.prerelease) match {
        case (None, None) => 0
        case (None, Some(_)) => 1  // Release > prerelease
        case (Some(_), None) => -1
        case (Some(a), Some(b)) => a.compare(b)
      }
    }
  }
}

case class VersionConstraint(
  operator: String,
  version: Version
) {
  def satisfies(v: Version): Boolean = operator match {
    case "=" | "==" => v == version
    case ">" => Version.ordering.gt(v, version)
    case ">=" => Version.ordering.gteq(v, version)
    case "<" => Version.ordering.lt(v, version)
    case "<=" => Version.ordering.lteq(v, version)
    case "~" => // Compatible version (same major.minor)
      v.major == version.major && v.minor == version.minor && 
      Version.ordering.gteq(v, version)
    case "^" => // Caret (compatible with major version)
      v.major == version.major && Version.ordering.gteq(v, version)
    case _ => false
  }
  
  override def toString: String = s"$operator$version"
}

object VersionConstraint {
  def parse(s: String): Either[String, VersionConstraint] = {
    val pattern = """^([~^><=]+)(.+)$""".r
    s.trim match {
      case pattern(op, ver) =>
        Version.parse(ver).map(v => VersionConstraint(op, v))
      case ver =>
        Version.parse(ver).map(v => VersionConstraint("=", v))
    }
  }
}

case class Package(
  name: String,
  version: Version,
  dependencies: Map[String, VersionConstraint] = Map.empty,
  description: Option[String] = None,
  author: Option[String] = None,
  license: Option[String] = None
)

case class PackageManifest(
  name: String,
  version: String,
  dependencies: Map[String, String] = Map.empty,
  devDependencies: Map[String, String] = Map.empty,
  description: Option[String] = None,
  author: Option[String] = None,
  license: Option[String] = None
)

case class LockFile(
  packages: Map[String, ResolvedPackage]
)

case class ResolvedPackage(
  name: String,
  version: Version,
  dependencies: Map[String, Version] = Map.empty
)

case class DependencyTree(
  name: String,
  version: Version,
  dependencies: List[DependencyTree] = Nil
) {
  def pretty(indent: Int = 0): String = {
    val prefix = "  " * indent
    val depStr = if (dependencies.isEmpty) "" else {
      "\n" + dependencies.map(_.pretty(indent + 1)).mkString("\n")
    }
    s"$prefix$name@$version$depStr"
  }
}
