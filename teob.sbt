// Fork-only projects (teob-cc), kept out of build.sbt so upstream syncs don't conflict.
// They are not aggregated by the upstream root projects: the release workflow publishes them
// explicitly, and they are tested with `pekko/test`.

// The fork publishes for Scala 2.13 and 3 only. Filtering upstream's list (instead of
// hardcoding it) keeps later Scala bumps from build.sbt. teob.sbt loads after build.sbt.
ThisBuild / crossScalaVersions ~= (_.filterNot(_.startsWith("2.12.")))

val PekkoVersion = "1.7.0"
// build.sbt's vals are not visible here; keep in step with its MUnitVersion
val TeobMUnitVersion = "1.1.0"

/**
 * Runs Pekko dispatchers on the Cats Effect compute pool, so actors and fibers share one set of
 * CPU threads. JVM only.
 */
lazy val pekko = project
  .in(file("pekko"))
  .dependsOn(LocalProject("coreJVM"))
  .settings(
    name := "cats-effect-pekko",
    libraryDependencies ++= Seq(
      "org.apache.pekko" %% "pekko-actor" % PekkoVersion,
      "org.scalameta" %% "munit" % TeobMUnitVersion % Test
    ),
    // new module: nothing upstream to check binary compatibility against
    mimaPreviousArtifacts := Set.empty,
    Test / fork := true,
    // exercised by the "blocking inside an actor" test
    Test / javaOptions ++= Seq(
      "-Dcats.effect.detectBlockOn=true",
      "-Dcats.effect.trackFiberContext=true")
  )

// Every CI job runs on GitHub-hosted standard runners, which are free for a public repository (larger
// runners are billed). build.sbt stays as upstream; this narrows its matrix to amd64 Linux, upstream's
// primary OS:
//  - The arm64, Windows and macOS legs are dropped. Exclusions that name a value no longer in the
//    matrix (those OSes, and Scala 2.12, dropped above) match nothing and are removed, because the
//    generator rejects them.
//  - The publish and dependency-submission jobs would otherwise keep their own default OS.
// build.sbt's PrimaryOS is not visible here; keep in step with it: its step conditions compare with it.
val TeobRunner = "ubuntu-latest"
ThisBuild / githubWorkflowOSes := List(TeobRunner)
ThisBuild / githubWorkflowGeneratedCI ~= (_.map { job =>
  val matrix = Map(
    "os" -> List(TeobRunner),
    "scala" -> job.scalas,
    "java" -> job.javas.map(_.render)) ++ job.matrixAdds
  job
    .withOses(List(TeobRunner))
    .withMatrixExcs(job.matrixExcs.filter(_.matching.forall {
      case (key, value) => matrix.get(key).exists(_.contains(value))
    }))
})
