resource "aws_vpc" "latency" {
  cidr_block = "10.20.0.0/16"

  tags = {
    Name = "latency-vpc"
  }
}