package pt.simplebooking

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching

@SpringBootApplication
@EnableCaching
class SimpleBookingApplication

fun main(args: Array<String>) {
	runApplication<SimpleBookingApplication>(*args)
}
