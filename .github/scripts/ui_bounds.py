import re
import sys
import xml.etree.ElementTree as ET

path, wanted = sys.argv[1], sys.argv[2]
root = ET.parse(path).getroot()
for node in root.iter("node"):
    if node.get("text") == wanted or node.get("content-desc") == wanted:
        bounds = node.get("bounds", "")
        nums = [int(value) for value in re.findall(r"-?\d+", bounds)]
        if len(nums) == 4:
            print((nums[0] + nums[2]) // 2, (nums[1] + nums[3]) // 2)
            sys.exit(0)
sys.stderr.write("UI text not found: " + wanted + "\n")
sys.exit(1)
