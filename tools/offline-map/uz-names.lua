
-- build.sh shu faylni tilemaker'ning process-openmaptiles.lua oxiriga qo'shadi.
-- name:uz bo'lmasa name olinadi; kirillcha nom o'zbek lotiniga o'giriladi.
local latin = {
	["а"]="a",["б"]="b",["в"]="v",["г"]="g",["д"]="d",["е"]="e",["ё"]="yo",["ж"]="j",["з"]="z",["и"]="i",["й"]="y",
	["к"]="k",["л"]="l",["м"]="m",["н"]="n",["о"]="o",["п"]="p",["р"]="r",["с"]="s",["т"]="t",["у"]="u",["ф"]="f",
	["х"]="x",["ц"]="ts",["ч"]="ch",["ш"]="sh",["щ"]="sh",["ъ"]="ʼ",["ы"]="i",["ь"]="",["э"]="e",["ю"]="yu",["я"]="ya",
	["ў"]="oʻ",["қ"]="q",["ғ"]="gʻ",["ҳ"]="h",
	["А"]="A",["Б"]="B",["В"]="V",["Г"]="G",["Д"]="D",["Е"]="E",["Ё"]="Yo",["Ж"]="J",["З"]="Z",["И"]="I",["Й"]="Y",
	["К"]="K",["Л"]="L",["М"]="M",["Н"]="N",["О"]="O",["П"]="P",["Р"]="R",["С"]="S",["Т"]="T",["У"]="U",["Ф"]="F",
	["Х"]="X",["Ц"]="Ts",["Ч"]="Ch",["Ш"]="Sh",["Щ"]="Sh",["Ъ"]="",["Ы"]="I",["Ь"]="",["Э"]="E",["Ю"]="Yu",["Я"]="Ya",
	["Ў"]="Oʻ",["Қ"]="Q",["Ғ"]="Gʻ",["Ҳ"]="H",
}
local vowels = {}
for _, letter in ipairs({"а","е","ё","и","о","у","э","ю","я","ў","А","Е","Ё","И","О","У","Э","Ю","Я","Ў","ъ","ь"}) do
	vowels[letter] = true
end

function UzLatin(name)
	if not name:find("[\208-\210]") then return name end
	local street = name:match("^[Уу]лица (.+)$") or name:match("^(.+) улица$")
	if street then name = street .. " koʻchasi" end
	local out, previous = {}, nil
	for letter in name:gmatch("[%z\1-\127\194-\244][\128-\191]*") do
		-- So'z boshida va unlidan keyin "е" -> "ye".
		if (letter == "е" or letter == "Е") and (not previous or vowels[previous] or not latin[previous]) then
			out[#out + 1] = letter == "е" and "ye" or "Ye"
		else
			out[#out + 1] = latin[letter] or letter
		end
		previous = letter
	end
	return table.concat(out)
end

function SetNameAttributes()
	local name = Find("name:uz")
	if name == "" then name = Find("name") end
	if name ~= "" then Attribute("name:latin", UzLatin(name)) end
end
-- Xotira rejimi name'ni o'zgarishsiz ko'chiradi deb hisoblaydi, bu yerda esa u o'zgaradi.
way_memo_values.name = nil
node_memo_values.name = nil
