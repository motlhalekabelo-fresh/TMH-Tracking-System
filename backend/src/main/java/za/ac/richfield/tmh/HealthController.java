package za.ac.richfield.tmh;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") public class HealthController { @GetMapping("/health") public String health(){ return "TMH API healthy"; } }
