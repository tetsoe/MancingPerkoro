extends Control

var preview: TextureRect
var gender_options := ["male", "female"]
var gender_idx := 0
var skin_idx := 0
var hair_idx := 0
var face_idx := 0
var clothes_idx := 0
var skin_colors := [Color(1,0.85,0.7), Color(0.9,0.7,0.5), Color(0.7,0.5,0.35), Color(0.45,0.3,0.2)]
var char_sprites := ["chef", "doctor", "gardener", "jogger", "mayor", "tourist", "firefighter", "grandma"]

func _ready() -> void:
	_build_ui()
	_update_preview()

func _build_ui() -> void:
	var bg = ColorRect.new()
	bg.color = Color(0.2, 0.3, 0.45)
	bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(bg)

	var title = Label.new()
	title.text = "Buat Karakter"
	title.position = Vector2(400, 30)
	title.add_theme_font_size_override("font_size", 26)
	add_child(title)

	preview = TextureRect.new()
	preview.custom_minimum_size = Vector2(160, 160)
	preview.position = Vector2(70, 120)
	preview.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	preview.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	add_child(preview)

	var x0 = 260
	_add_option("Gender", x0, 120, func(): _cycle("gender"))
	_add_option("Warna Kulit", x0, 170, func(): _cycle("skin"))
	_add_option("Rambut", x0, 220, func(): _cycle("hair"))
	_add_option("Wajah", x0, 270, func(): _cycle("face"))
	_add_option("Baju", x0, 320, func(): _cycle("clothes"))

	var btn = Button.new()
	btn.text = "Simpan"
	btn.position = Vector2(400, 420)
	btn.size = Vector2(160, 40)
	btn.pressed.connect(_on_save)
	add_child(btn)

	var btn2 = Button.new()
	btn2.text = "Kembali"
	btn2.position = Vector2(260, 420)
	btn2.size = Vector2(120, 40)
	btn2.pressed.connect(func(): get_tree().change_scene_to_file("res://scenes/Login.tscn"))
	add_child(btn2)

func _add_option(label: String, x: int, y: int, cb: Callable) -> void:
	var l = Label.new()
	l.text = label
	l.position = Vector2(x, y)
	add_child(l)
	var b = Button.new()
	b.text = "Ganti"
	b.position = Vector2(x + 160, y - 4)
	b.size = Vector2(90, 32)
	b.pressed.connect(cb)
	add_child(b)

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
			clothes_idx = (clothes_idx + 1) % 4
			GameState.clothes = clothes_idx
	_update_preview()

func _update_preview() -> void:
	var sprite_name = char_sprites[ (gender_idx * 4 + clothes_idx) % char_sprites.size() ]
	GameState.character_sprite = sprite_name
	var tex = load("res://assets/chars/" + sprite_name + ".png")
	if tex:
		preview.texture = tex
	preview.modulate = skin_colors[skin_idx]

func _on_save() -> void:
	GameState.gender = gender_options[gender_idx]
	GameState.skin_color = skin_idx
	GameState.hair = hair_idx
	GameState.face = face_idx
	GameState.clothes = clothes_idx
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
	await Network.http_post("/api/save_character", payload)
	get_tree().change_scene_to_file("res://scenes/World.tscn")