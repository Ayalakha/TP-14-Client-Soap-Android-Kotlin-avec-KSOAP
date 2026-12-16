package ma.projet.soapclient.ws

import ma.projet.soapclient.beans.Compte
import ma.projet.soapclient.beans.TypeCompte
import org.ksoap2.SoapEnvelope
import org.ksoap2.serialization.MarshalFloat
import org.ksoap2.serialization.SoapObject
import org.ksoap2.serialization.SoapSerializationEnvelope
import org.ksoap2.transport.HttpTransportSE
import java.text.SimpleDateFormat
import java.util.*

class Service {
    private val NAMESPACE = "http://ws.soapAcount/"
    private val URL = "http://10.0.2.2:8082/services/ws"   // 10.0.2.2 = localhost du PC vu depuis l'émulateur
    private val METHOD_GET_COMPTES = "getComptes"
    private val METHOD_CREATE_COMPTE = "createCompte"
    private val METHOD_DELETE_COMPTE = "deleteCompte"

    /** Construit une enveloppe SOAP 1.1 pour la requête donnée. */
    private fun newEnvelope(request: SoapObject) =
        SoapSerializationEnvelope(SoapEnvelope.VER11).apply {
            dotNet = false
            setOutputSoapObject(request)
            // ksoap2 ne sait pas sérialiser les Double sans ce marshal ("Cannot serialize: 1000.0")
            MarshalFloat().register(this)
        }

    /**
     * Récupère la liste des comptes via le service SOAP.
     */
    fun getComptes(): List<Compte> {
        val request = SoapObject(NAMESPACE, METHOD_GET_COMPTES)
        val envelope = newEnvelope(request)
        val transport = HttpTransportSE(URL)
        val comptes = mutableListOf<Compte>()

        try {
            transport.call("", envelope)
            val response = envelope.bodyIn as SoapObject
            for (i in 0 until response.propertyCount) {
                val soapCompte = response.getProperty(i) as? SoapObject ?: continue
                val compte = Compte(
                    id = soapCompte.getPropertySafelyAsString("id")?.toLongOrNull(),
                    solde = soapCompte.getPropertySafelyAsString("solde")?.toDoubleOrNull() ?: 0.0,
                    dateCreation = parseDate(soapCompte.getPropertySafelyAsString("dateCreation")),
                    type = parseType(soapCompte.getPropertySafelyAsString("type"))
                )
                comptes.add(compte)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return comptes
    }

    /**
     * Crée un nouveau compte via le service SOAP.
     * @param solde Solde initial du compte.
     * @param type Type du compte (COURANT ou EPARGNE).
     */
    fun createCompte(solde: Double, type: TypeCompte): Boolean {
        val request = SoapObject(NAMESPACE, METHOD_CREATE_COMPTE).apply {
            addProperty("solde", solde)
            addProperty("type", type.name)
        }
        val envelope = newEnvelope(request)
        val transport = HttpTransportSE(URL)

        return try {
            transport.call("", envelope)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Supprime un compte en fonction de son ID via le service SOAP.
     * @param id Identifiant du compte à supprimer.
     */
    fun deleteCompte(id: Long): Boolean {
        val request = SoapObject(NAMESPACE, METHOD_DELETE_COMPTE).apply {
            addProperty("id", id)
        }
        val envelope = newEnvelope(request)
        val transport = HttpTransportSE(URL)

        return try {
            transport.call("", envelope)
            // La réponse est un SoapPrimitive ("true"/"false"), pas un Boolean :
            // un cast direct "as Boolean" lèverait une ClassCastException.
            envelope.response?.toString()?.toBoolean() ?: false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Parse "yyyy-MM-dd..." (xsd:date ou xsd:dateTime) ; date du jour si absent/invalide. */
    private fun parseDate(value: String?): Date =
        try {
            if (value.isNullOrBlank()) Date()
            else SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value) ?: Date()
        } catch (e: Exception) {
            Date()
        }

    /** Convertit la chaîne reçue en TypeCompte ; COURANT par défaut. */
    private fun parseType(value: String?): TypeCompte =
        TypeCompte.values().firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
            ?: TypeCompte.COURANT
}
