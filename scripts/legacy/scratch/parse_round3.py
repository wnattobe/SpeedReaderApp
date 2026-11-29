import json

with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round3_copilot_result.json", "r", encoding="utf-8") as f:
    data = json.load(f)

content = data["content"]
print("Content length:", len(content))
print("Preview:\n")
print(content[:2000])

with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round3_response.md", "w", encoding="utf-8") as f:
    f.write(content)
print("\nWrote full markdown to scratch/round3_response.md")
