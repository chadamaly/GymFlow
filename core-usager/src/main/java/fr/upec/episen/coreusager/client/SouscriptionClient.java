package fr.upec.episen.coreusager.client;
import fr.upec.episen.coreusager.dto.AbonnementDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;
@Component
public class SouscriptionClient extends RestClientSupport {
 public SouscriptionClient(RestClient.Builder b,@Value("${clients.souscription.url}") String url){super(b,url);}
 public List<AbonnementDto> moi(String token){var body=get("/abonnements/moi",token).retrieve().body(AbonnementDto[].class);return body==null?List.of():List.of(body);}
 public AbonnementDto creer(String token,fr.upec.episen.coreusager.dto.NouvelAbonnement d){return post("/abonnements",token).body(d).retrieve().body(AbonnementDto.class);}
}
