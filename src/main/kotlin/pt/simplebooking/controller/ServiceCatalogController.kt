package pt.simplebooking.controller

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.request.CreateServiceRequest
import pt.simplebooking.models.dto.response.ServiceCatalogAdminResponse
import pt.simplebooking.models.dto.response.ServiceCatalogResponse
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.ServiceCatalogService

@RestController
class ServiceCatalogController(
    private val serviceCatalogService: ServiceCatalogService,
    private val firebaseTokenService: FirebaseTokenService
) {
    @PostMapping("/service-catalog/create")
    fun createService(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: CreateServiceRequest
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        serviceCatalogService.createService(request, decodedToken)
        return ResponseEntity.status(HttpStatus.CREATED).build()
    }

    @DeleteMapping("/service-catalog/{id}")
    fun deleteServiceCatalog(
        @PathVariable("id") id: String,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        serviceCatalogService.deleteServiceCatalog(id, idToken)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/service-catalog/admin")
    fun getServiceCatalogAdmin(
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<List<ServiceCatalogAdminResponse>> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        return ResponseEntity.ok(
            serviceCatalogService.getServiceCatalogAdmin(idToken)
        )
    }

    @GetMapping("/service-catalog/{businessId}")
    fun getServiceCatalogs(
        @PathVariable("businessId") businessId: String
        ): ResponseEntity<List<ServiceCatalogResponse>> =
        ResponseEntity.ok(
            serviceCatalogService.getServiceCatalogByBusinessId(businessId)
        )
}
