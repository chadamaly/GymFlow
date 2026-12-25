package fr.upec.episen.coreusager.client;
import fr.upec.episen.coreusager.dto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
@Component
public class UtilisateurClient extends RestClientSupport {
 public UtilisateurClient(RestClient.Builder b,@Value("${clients.utilisateur.url}") String url){super(b,url);}
 public ProfilDto moi(String token){return get("/utilisateurs/moi",token).retrieve().body(ProfilDto.class);}
 public ProfilDto modifier(String token,ProfilMiseAJour d){return put("/utilisateurs/moi",token).body(d).retrieve().body(ProfilDto.class);}
}
