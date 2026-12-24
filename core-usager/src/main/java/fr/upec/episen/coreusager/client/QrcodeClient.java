package fr.upec.episen.coreusager.client;
import fr.upec.episen.coreusager.dto.QrDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
@Component
public class QrcodeClient extends RestClientSupport {
 public QrcodeClient(RestClient.Builder b,@Value("${clients.qrcode.url}") String url){super(b,url);}
 public QrDto qr(String token){return get("/acces/qr",token).retrieve().body(QrDto.class);}
}
