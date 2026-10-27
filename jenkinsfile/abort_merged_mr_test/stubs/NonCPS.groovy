import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy

/** Test-only stand-in for com.cloudbees.groovy.cps.NonCPS, which Jenkins imports by default. */
@Retention(RetentionPolicy.RUNTIME)
@interface NonCPS {}
