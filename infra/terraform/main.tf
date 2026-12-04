resource "aws_vpc" "latency" {
  cidr_block = "10.20.0.0/16"

  tags = {
    Name = "latency-vpc"
  }
}

resource "aws_internet_gateway" "latency" {
  vpc_id = aws_vpc.latency.id

  tags = {
    Name = "latency-igw"
  }
}

resource "aws_subnet" "public" {
  vpc_id                  = aws_vpc.latency.id
  cidr_block              = "10.20.1.0/24"

  tags = {
    Name = "latency-public"
  }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.latency.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.latency.id
  }

  tags = {
    Name = "latency-public-rt"
  }
}

resource "aws_route_table_association" "public" {
  subnet_id      = aws_subnet.public.id
  route_table_id = aws_route_table.public.id
}