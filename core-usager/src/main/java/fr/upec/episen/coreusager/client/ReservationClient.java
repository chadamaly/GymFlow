package fr.upec.episen.coreusager.client;
import fr.upec.episen.coreusager.dto.ReservationDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;
@Component
public class ReservationClient extends RestClientSupport {
 public ReservationClient(RestClient.Builder b,@Value("${clients.reservation.url}") String url){super(b,url);}
 public List<ReservationDto> provisoires(String token){var body=get("/reservations/provisoires",token).retrieve().body(ReservationDto[].class);return body==null?List.of():List.of(body);}
 public ReservationDto creer(String token,fr.upec.episen.coreusager.dto.NouvelleReservation d){return post("/reservations/provisoires",token).body(d).retrieve().body(ReservationDto.class);}
}
