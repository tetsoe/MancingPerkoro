extends Control

var preview: AnimatedSprite2D
var gender_options := ["male", "female"]
var gender_idx := 0
var skin_idx := 0
var hair_idx := 0
var face_idx := 0
var clothes_idx := 0
var facing_idx := 0
var facings := ["s", "e", "n", "w"]
var hair_tints := [Color(0.4, 0.25, 0.15), Color(0.7, 0.5, 0.2), Color(0.1, 0.1, 0.1), Color(0.8, 0.3, 0.2)]
var status_label: Label
var skin_colors := [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
var male_sprites := ["chef", "doctor", "firefighter", "mayor", "jogger"]
var female_sprites := ["gardener", "grandma", "tourist", "doctor", "jogger"]

func _ready() -> void:
	# Restore saved index.
	if GameState.gender == "female":
		gender_idx = 1
	skin_idx = GameState.skin_color
	hair_idx = GameState.hair
	face_idx = GameState.face
	clothes_idx = GameState.clothes
	_build_ui()
	_update_preview()

func _build_ui() -> void:
	var bg = TextureRect.new()
	bg.texture = load("res://assets/tiles/grass.png")
	bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	bg.stretch_mode = TextureRect.STRETCH_SCALE
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var shade = ColorRect.new()
	shade.color = Color(0, 0, 0, 0.3)
	shade.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(shade)

	var panel = TextureRect.new()
	panel.texture = load("res://assets/ui/panel.png")
	panel.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	panel.stretch_mode = TextureRect.STRETCH_SCALE
	panel.position = Vector2(40, 70)
	panel.size = Vector2(880, 400)
	add_child(panel)

	var title = Label.new()
	title.text = "Buat Karakter"
	title.position = Vector2(390, 25)
	title.add_theme_font_size_override("font_size", 28)
	title.add_theme_color_override("font_color", Color(1, 0.95, 0.7))
	title.add_theme_color_override("font_outline_color", Color(0.1, 0.1, 0.1))
	title.add_theme_constant_override("outline_size", 3)
	add_child(title)

	preview = AnimatedSprite2D.new()
	preview.position = Vector2(180, 230)
	preview.scale = Vector2(1.6, 1.6)
	add_child(preview)

	var x0 = 360
	_add_option("Gender", x0, 110, func(): _cycle("gender"))
	_add_option("Warna Kulit", x0, 165, func(): _cycle("skin"))
	_add_option("Rambut", x0, 220, func(): _cycle("hair"))
	_add_option("Wajah", x0, 275, func(): _cycle("face"))
	_add_option("Baju", x0, 330, func(): _cycle("clothes"))

	var rotate_btn = _make_button("Putar", Vector2(700, 110))
	rotate_btn.size = Vector2(120, 34)
	rotate_btn.pressed.connect(_rotate_facing)
	add_child(rotate_btn)

	status_label = Label.new()
	status_label.position = Vector2(360, 395)
	status_label.size = Vector2(420, 30)
	add_child(status_label)

	var btn = _make_button("Simpan", Vector2(560, 405))
	btn.pressed.connect(_on_save)
	add_child(btn)

	var btn2 = _make_button("Kembali", Vector2(380, 405))
	btn2.pressed.connect(func(): get_tree().change_scene_to_file("res://scenes/Login.tscn"))
	add_child(btn2)

func _add_option(label: String, x: int, y: int, cb: Callable) -> void:
	var l = Label.new()
	l.text = label
	l.position = Vector2(x, y)
	l.size = Vector2(150, 30)
	add_child(l)
	var value = Label.new()
	value.name = "Value_" + label
	value.position = Vector2(x + 160, y)
	value.size = Vector2(180, 30)
	add_child(value)
	var b = _make_button("Ganti", Vector2(x + 350, y - 4))
	b.size = Vector2(100, 34)
	b.pressed.connect(cb)
	add_child(b)

func _update_option_values() -> void:
	_set_value("Gender", gender_options[gender_idx].capitalize())
	_set_value("Warna Kulit", str(skin_idx + 1))
	_set_value("Rambut", str(hair_idx + 1))
	_set_value("Wajah", str(face_idx + 1))
	var sprites = _sprites()
	_set_value("Baju", sprites[clothes_idx % sprites.size()].capitalize())

func _set_value(label: String, text: String) -> void:
	var node = get_node_or_null("Value_" + label)
	if node:
		node.text = text

func _sprites() -> Array:
	return female_sprites if gender_idx == 1 else male_sprites

func _cycle(what: String) -> void:
	match what:
		"gender":
			gender_idx = (gender_idx + 1) % gender_options.size()
			GameState.gender = gender_options[gender_idx]
		"skin":
			skin_idx = (skin_idx + 1) % skin_colors.size()
			GameState.skin_color = skin_idx
		"hair":
			hair_idx = (hair_idx + 1) % 4
			GameState.hair = hair_idx
		"face":
			face_idx = (face_idx + 1) % 4
			GameState.face = face_idx
		"clothes":
			var sprites = _sprites()
			clothes_idx = (clothes_idx + 1) % sprites.size()
			GameState.clothes = clothes_idx
	_update_preview()
	_update_option_values()

func _rotate_facing() -> void:
	facing_idx = (facing_idx + 1) % facings.size()
	_update_preview()
	_update_option_values()

func _update_preview() -> void:
	var sprites = _sprites()
	var idx = (clothes_idx + hair_idx + face_idx) % sprites.size()
	var sprite_name = sprites[idx]
	GameState.character_sprite = sprite_name
	var path = "res://assets/chars/" + sprite_name + ".tres"
	var frames = load(path)
	if frames and preview:
		preview.sprite_frames = frames
		preview.play("idle-" + facings[facing_idx])
	preview.modulate = skin_colors[skin_idx] * hair_tints[hair_idx]
	preview.scale = Vector2(1.5 + face_idx * 0.1, 1.5 + face_idx * 0.1)

func _make_button(text: String, pos: Vector2) -> Button:
	var b = Button.new()
	b.text = text
	b.position = pos
	b.size = Vector2(150, 40)
	var tex = load("res://assets/ui/button-blue-normal.png")
	if tex:
		b.icon = tex
		b.expand_icon = true
	return b

func _on_save() -> void:
	GameState.gender = gender_options[gender_idx]
	GameState.skin_color = skin_idx
	GameState.hair = hair_idx
	GameState.face = face_idx
	GameState.clothes = clothes_idx
	var sprites = _sprites()
	GameState.character_sprite = sprites[clothes_idx % sprites.size()]
	var payload = {
		"token": GameState.token,
		"username": GameState.player_name,
		"character": {
			"gender": GameState.gender,
			"skin": GameState.skin_color,
			"hair": GameState.hair,
			"face": GameState.face,
			"clothes": GameState.clothes,
			"sprite": GameState.character_sprite
		}
	}
	var res = await Network.http_post("/api/save_character", payload)
	if res.has("data") and res.data.has("ok") and res.data.ok:
		status_label.text = "Karakter tersimpan."
		get_tree().change_scene_to_file("res://scenes/World.tscn")
	else:
		status_label.text = "Gagal menyimpan karakter."