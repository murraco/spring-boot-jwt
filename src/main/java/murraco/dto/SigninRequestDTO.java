package murraco.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Body of the signin request. */
@Data
@NoArgsConstructor
public class SigninRequestDTO {

  @Schema(description = "Username", example = "client")
  @NotBlank
  private String username;

  @Schema(description = "Password", example = "client123456")
  @NotBlank
  private String password;

}
