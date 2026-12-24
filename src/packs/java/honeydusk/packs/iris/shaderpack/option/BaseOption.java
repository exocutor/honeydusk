package honeydusk.packs.iris.shaderpack.option;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public abstract class BaseOption {
	@NonNull
	private final OptionType type;
	@NonNull
	private final String name;
	@Nullable
	private final String comment;

	BaseOption(@NonNull OptionType type, @NonNull String name, @Nullable String comment) {
		this.type = type;
		this.name = name;

		if (comment == null || comment.isEmpty()) {
			this.comment = null;
		} else {
			this.comment = comment;
		}
	}

	@NonNull
	public OptionType getType() {
		return type;
	}

	@NonNull
	public String getName() {
		return name;
	}

	public Optional<String> getComment() {
		return Optional.ofNullable(comment);
	}
}
